# 有給休暇申請機能 — 設計

要求仕様（`docs/feature-2/requirements.md`）をもとに設計。

---

## 1. ドメイン分析

### 新規ドメイン

| ドメイン | 責務 | 主な Entity |
|---------|------|------------|
| leave | 有給休暇の申請・承認・残日数管理 | LeaveRequest, LeaveGrant |

### Entity 定義

#### LeaveRequest（有給休暇申請）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| requester | Employee | FK, NOT NULL | 申請者 |
| approver | Employee | FK, nullable | 承認/却下した上長 |
| startDate | LocalDate | NOT NULL | 開始日 |
| endDate | LocalDate | NOT NULL | 終了日（半日休・1日の場合は startDate と同じ） |
| leaveType | LeaveType (enum) | NOT NULL | FULL_DAY / AM_HALF / PM_HALF |
| consumedDays | BigDecimal | NOT NULL | 消化日数（全日: endDate-startDate+1、半日: 0.5） |
| reason | String | NOT NULL | 申請理由 |
| status | LeaveRequestStatus (enum) | NOT NULL | ステータス |
| version | Long | @Version | 楽観ロック |
| createdAt | Instant | NOT NULL | |
| updatedAt | Instant | NOT NULL | |

ビジネスルール:
- 半日休（AM_HALF / PM_HALF）は `startDate == endDate` かつ `consumedDays = 0.5`
- 同日に午前休と午後休を別々に申請することは不可（全日休に変更して申請する）
- 一括申請（startDate < endDate）は `leaveType = FULL_DAY` のみ
- 一括申請の消化日数は営業日数（土日除外）で算出する
- 申請時に残日数（PENDING 分も仮引き当て済み）>= consumedDays であること
- 承認フローは勤怠修正（FIX）と同じルール
- 上長が自分の有給を申請した場合は即 APPROVED（自動承認）

#### LeaveGrant（有給付与記録）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| employee | Employee | FK, NOT NULL | 対象社員 |
| fiscalYear | int | NOT NULL | 付与年度（例: 2026 = 2026年4月〜2027年3月） |
| grantedDays | BigDecimal | NOT NULL | 付与日数 |
| grantDate | LocalDate | NOT NULL | 付与日（通常 4/1） |
| expiryDate | LocalDate | NOT NULL | 失効日（付与日の 2 年後の 3/31） |
| version | Long | @Version | 楽観ロック |
| createdAt | Instant | NOT NULL | |
| updatedAt | Instant | NOT NULL | |

ビジネスルール:
- 付与方式: デモ用に Flyway seed で初期データとして付与済みにする（自動バッチは実装しない）
- 付与日数は勤続年数に応じた労基法テーブルに準拠
- 失効日 = 付与日 + 2 年（翌々年度末 3/31）
- 残日数 = Σ(有効な付与日数) − Σ(APPROVED + CANCEL_PENDING + PENDING の消化日数)
- 消化順序: 失効日が早い付与分（繰越分）から先に消化

### Enum 定義

#### LeaveType（休暇種別）

```
FULL_DAY  — 全日休
AM_HALF   — 午前休（始業〜13:45）
PM_HALF   — 午後休（13:45〜終業）
```

#### LeaveRequestStatus（申請ステータス）

```
PENDING         — 申請中
APPROVED        — 承認済み
REJECTED        — 却下
WITHDRAWN       — 取り下げ済み（承認前に本人キャンセル）
CANCEL_PENDING  — 取り消し申請中（承認後に取り消し申請）
CANCELLED       — 取り消し済み（取り消し承認完了）
```

ステータス遷移:
```
PENDING → APPROVED → CANCEL_PENDING → CANCELLED
   ↓         ↑（取り消し却下時）    
REJECTED  CANCEL_PENDING → APPROVED（取り消し却下）
   
PENDING → WITHDRAWN
```

### Value Object

#### LeaveBalance（有給残日数）

計算結果を返す Value Object。DB には保存しない。

| フィールド | 型 | 説明 |
|-----------|-----|------|
| totalGrantedDays | BigDecimal | 有効な付与日数合計 |
| usedDays | BigDecimal | 消化済み日数（APPROVED + CANCEL_PENDING + PENDING） |
| remainingDays | BigDecimal | 残日数 = totalGrantedDays - usedDays |
| expiringDays | BigDecimal | 今年度末に失効する日数 |
| grants | List\<GrantDetail\> | 付与明細（年度・付与日数・残日数） |

---

## 2. DB 設計

### leave_requests（有給休暇申請）

| カラム | 型 | 制約 | 説明 |
|--------|-----|------|------|
| id | uuid | PK | UUID v7 |
| requester_id | uuid | FK → employees(id), NOT NULL | 申請者 |
| approver_id | uuid | FK → employees(id) | 承認/却下した上長 |
| start_date | date | NOT NULL | 開始日 |
| end_date | date | NOT NULL | 終了日 |
| leave_type | varchar(20) | NOT NULL, CHECK | FULL_DAY / AM_HALF / PM_HALF |
| consumed_days | decimal(4,1) | NOT NULL | 消化日数 |
| reason | varchar(500) | NOT NULL | 申請理由 |
| status | varchar(20) | NOT NULL, CHECK | PENDING / APPROVED / REJECTED / WITHDRAWN / CANCEL_PENDING / CANCELLED |
| version | bigint | NOT NULL, DEFAULT 0 | 楽観ロック |
| created_at | timestamp with time zone | NOT NULL | |
| updated_at | timestamp with time zone | NOT NULL | |

```sql
CREATE TABLE leave_requests (
    id UUID PRIMARY KEY,
    requester_id UUID NOT NULL REFERENCES employees(id),
    approver_id UUID REFERENCES employees(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    leave_type VARCHAR(20) NOT NULL CHECK (leave_type IN ('FULL_DAY', 'AM_HALF', 'PM_HALF')),
    consumed_days DECIMAL(4,1) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN', 'CANCEL_PENDING', 'CANCELLED')),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_leave_requests_requester ON leave_requests(requester_id);
CREATE INDEX idx_leave_requests_status ON leave_requests(status);
CREATE INDEX idx_leave_requests_dates ON leave_requests(start_date, end_date);
```

### leave_grants（有給付与記録）

| カラム | 型 | 制約 | 説明 |
|--------|-----|------|------|
| id | uuid | PK | UUID v7 |
| employee_id | uuid | FK → employees(id), NOT NULL | 対象社員 |
| fiscal_year | integer | NOT NULL | 付与年度 |
| granted_days | decimal(4,1) | NOT NULL | 付与日数 |
| grant_date | date | NOT NULL | 付与日 |
| expiry_date | date | NOT NULL | 失効日 |
| version | bigint | NOT NULL, DEFAULT 0 | 楽観ロック |
| created_at | timestamp with time zone | NOT NULL | |
| updated_at | timestamp with time zone | NOT NULL | |

```sql
CREATE TABLE leave_grants (
    id UUID PRIMARY KEY,
    employee_id UUID NOT NULL REFERENCES employees(id),
    fiscal_year INTEGER NOT NULL,
    granted_days DECIMAL(4,1) NOT NULL,
    grant_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (employee_id, fiscal_year)
);

CREATE INDEX idx_leave_grants_employee ON leave_grants(employee_id);
CREATE INDEX idx_leave_grants_expiry ON leave_grants(expiry_date);
```

### インデックス設計

| テーブル | インデックス | 用途 |
|---------|------------|------|
| leave_requests | `idx_leave_requests_requester` | 自分の申請一覧 |
| leave_requests | `idx_leave_requests_status` | ステータス別フィルタ（承認待ち） |
| leave_requests | `idx_leave_requests_dates` | 日付範囲での重複チェック |
| leave_grants | `idx_leave_grants_employee` | 社員別の付与一覧 |
| leave_grants | `idx_leave_grants_expiry` | 失効日での絞り込み |

### Flyway マイグレーション

| ファイル | 内容 |
|---------|------|
| `V6__create_leave_grants.sql` | leave_grants テーブル |
| `V7__create_leave_requests.sql` | leave_requests テーブル + インデックス |

### ER 図（有給関連）

```
┌─────────────────────────┐
│       employees         │
│                         │
│  id (PK)                │
│  ...                    │
└──────┬───────┬──────────┘
       │1      │1
       │       │
    N  │       │  N
┌──────▼───────────┐  ┌──────▼───────────────┐
│  leave_grants    │  │  leave_requests      │
├──────────────────┤  ├──────────────────────┤
│ id (PK)          │  │ id (PK)              │
│ employee_id (FK) │  │ requester_id (FK)    │
│ fiscal_year (UQ) │  │ approver_id (FK)     │
│ granted_days     │  │ start_date           │
│ grant_date       │  │ end_date             │
│ expiry_date      │  │ leave_type           │
│ version          │  │ consumed_days        │
│ created_at       │  │ reason               │
│ updated_at       │  │ status               │
└──────────────────┘  │ version              │
                      │ created_at           │
                      │ updated_at           │
                      └──────────────────────┘
```

---

## 3. API 設計

### エンドポイント一覧

| メソッド | パス | 説明 | 権限 |
|---------|------|------|------|
| POST | `/api/leaves` | 有給申請 | 全ロール |
| GET | `/api/leaves` | 自分の申請一覧 | 全ロール |
| PATCH | `/api/leaves/{id}/withdraw` | 取り下げ | 全ロール |
| PATCH | `/api/leaves/{id}/cancel` | 取り消し申請 | 全ロール |
| GET | `/api/leaves/pending` | 承認待ち一覧 | 上長 |
| PATCH | `/api/leaves/{id}/approve` | 承認 | 上長 |
| PATCH | `/api/leaves/{id}/reject` | 却下 | 上長 |
| PATCH | `/api/leaves/{id}/approve-cancel` | 取り消し承認 | 上長 |
| PATCH | `/api/leaves/{id}/reject-cancel` | 取り消し却下 | 上長 |
| GET | `/api/leaves/balance` | 自分の残日数 | 全ロール |
| GET | `/api/leaves/balance/all` | 全社員の残日数一覧 | 管理者 |

---

### POST /api/leaves

有給休暇を申請する。

Request:
```json
{
  "startDate": "2026-07-14",
  "endDate": "2026-07-16",
  "leaveType": "FULL_DAY",
  "reason": "私用のため"
}
```

- 一括申請: `startDate < endDate`（`leaveType` は `FULL_DAY` のみ）。消化日数は営業日数（土日除外）
- 半日休: `startDate == endDate`、`leaveType` は `AM_HALF` or `PM_HALF`
- 同日に午前休と午後休を別々に申請不可（全日休に変更して申請する）
- 上長が申請した場合は即 APPROVED（自動承認）

Response (201):
```json
{
  "id": "019059d1-...",
  "startDate": "2026-07-14",
  "endDate": "2026-07-16",
  "leaveType": "FULL_DAY",
  "consumedDays": 3.0,
  "reason": "私用のため",
  "status": "PENDING",
  "createdAt": "2026-07-10T02:00:00Z"
}
```

- 上長の場合: `"status": "APPROVED"`, `"approverName": "(自己承認)"`

Error:
- (400): バリデーションエラー（一括申請で半日休を指定 / endDate < startDate / 同日に既に半日休申請済みで半日休を追加）
- (409): 残日数不足（PENDING 分含む）/ 同日に既に全日休申請済み

---

### GET /api/leaves

自分の有給申請一覧。

Query Parameters:
- `status` (任意): ステータスで絞り込み
- `year` (任意): 年度（例: `2026`）で絞り込み

Response (200):
```json
[
  {
    "id": "019059d1-...",
    "startDate": "2026-07-14",
    "endDate": "2026-07-16",
    "leaveType": "FULL_DAY",
    "consumedDays": 3.0,
    "reason": "私用のため",
    "status": "APPROVED",
    "approverName": "鈴木課長",
    "createdAt": "2026-07-10T02:00:00Z"
  }
]
```

---

### PATCH /api/leaves/{id}/withdraw

承認前の申請を取り下げる（本人のみ）。

Request: ボディなし

Response (200): 更新後の申請情報（`status: "WITHDRAWN"`）

Error:
- (403): 他人の申請
- (409): ステータスが PENDING でない

---

### PATCH /api/leaves/{id}/cancel

承認済みの有給を取り消し申請する（本人のみ）。

Request: ボディなし

Response (200): 更新後の申請情報（`status: "CANCEL_PENDING"`）

Error:
- (403): 他人の申請
- (409): ステータスが APPROVED でない

---

### GET /api/leaves/pending

自部署メンバーの承認待ち申請一覧（PENDING + CANCEL_PENDING）。上長向け。

Response (200):
```json
[
  {
    "id": "019059d1-...",
    "requesterId": "019059a1-...",
    "requesterName": "田中太郎",
    "startDate": "2026-07-14",
    "endDate": "2026-07-16",
    "leaveType": "FULL_DAY",
    "consumedDays": 3.0,
    "reason": "私用のため",
    "status": "PENDING",
    "createdAt": "2026-07-10T02:00:00Z"
  }
]
```

---

### PATCH /api/leaves/{id}/approve

有給申請を承認する。

Request: ボディなし

Response (200): 更新後の申請情報（`status: "APPROVED"`）

Error: (409): 楽観ロックエラー / ステータスが PENDING でない

---

### PATCH /api/leaves/{id}/reject

有給申請を却下する。

Request:
```json
{ "reason": "業務上の都合により" }
```

Response (200): 更新後の申請情報（`status: "REJECTED"`）

Error: (409): 楽観ロックエラー / ステータスが PENDING でない

---

### PATCH /api/leaves/{id}/approve-cancel

取り消し申請を承認する。消化日数が残日数に戻る。

Request: ボディなし

Response (200): 更新後の申請情報（`status: "CANCELLED"`）

Error: (409): ステータスが CANCEL_PENDING でない

---

### PATCH /api/leaves/{id}/reject-cancel

取り消し申請を却下する。有給は有効なまま。

Request: ボディなし

Response (200): 更新後の申請情報（`status: "APPROVED"`）

Error: (409): ステータスが CANCEL_PENDING でない

---

### GET /api/leaves/balance

自分の有給残日数を取得する。

Response (200):
```json
{
  "totalGrantedDays": 20.0,
  "usedDays": 5.5,
  "remainingDays": 14.5,
  "expiringDays": 3.0,
  "grants": [
    {
      "fiscalYear": 2025,
      "grantedDays": 10.0,
      "remainingDays": 3.0,
      "grantDate": "2025-04-01",
      "expiryDate": "2027-03-31"
    },
    {
      "fiscalYear": 2026,
      "grantedDays": 11.0,
      "remainingDays": 11.0,
      "grantDate": "2026-04-01",
      "expiryDate": "2028-03-31"
    }
  ]
}
```

`expiringDays`: 今年度末（3/31）に失効する繰越分の残日数

---

### GET /api/leaves/balance/all

全社員の有給残日数一覧。管理者向け。

Query Parameters:
- `departmentId` (任意): 部署で絞り込み

Response (200):
```json
{
  "balances": [
    {
      "employeeId": "019059a1-...",
      "employeeName": "田中太郎",
      "departmentName": "開発部",
      "totalGrantedDays": 20.0,
      "usedDays": 5.5,
      "remainingDays": 14.5
    }
  ]
}
```

---

## 4. 権限マトリクス（有給関連）

| エンドポイント | 未認証 | 一般社員 | 上長 | 管理者 |
|--------------|--------|---------|------|--------|
| POST /api/leaves | - | o | o | o |
| GET /api/leaves | - | o | o | o |
| PATCH /api/leaves/{id}/withdraw | - | o | o | o |
| PATCH /api/leaves/{id}/cancel | - | o | o | o |
| GET /api/leaves/pending | - | - | o | - |
| PATCH /api/leaves/{id}/approve | - | - | o | - |
| PATCH /api/leaves/{id}/reject | - | - | o | - |
| PATCH /api/leaves/{id}/approve-cancel | - | - | o | - |
| PATCH /api/leaves/{id}/reject-cancel | - | - | o | - |
| GET /api/leaves/balance | - | o | o | o |
| GET /api/leaves/balance/all | - | - | - | o |

---

## 5. パッケージ構成（追加）

```
com.example.attendance
└── leave/                — 有給休暇（申請・承認・残日数）
    ├── controller/
    │   └── LeaveController.java
    ├── service/
    │   ├── LeaveService.java          (interface)
    │   ├── LeaveServiceImpl.java
    │   ├── LeaveGrantService.java     (interface)
    │   └── LeaveGrantServiceImpl.java
    ├── repository/
    │   ├── LeaveRequestRepository.java
    │   └── LeaveGrantRepository.java
    ├── entity/
    │   ├── LeaveRequest.java
    │   └── LeaveGrant.java
    └── dto/
        ├── LeaveRequestCreateRequest.java   (record)
        ├── LeaveRequestResponse.java        (record)
        ├── LeaveRejectRequest.java          (record)
        ├── LeaveBalanceResponse.java        (record)
        └── LeaveBalanceAllResponse.java     (record)
```

ドメイン間の依存:
- `leave` → `employee`（申請者・承認者の参照）

---

## 6. 有給付与の計算ロジック

### 付与日数テーブル（労基法準拠）

```java
// 勤続年数 → 付与日数
0.5年  → 10日
1.5年  → 11日
2.5年  → 12日
3.5年  → 14日
4.5年  → 16日
5.5年  → 18日
6.5年〜 → 20日
```

### 付与タイミング

- 基準日: 毎年 4/1
- 実装方式: **Flyway seed（初期データ）で付与済みにする**（自動バッチは実装しない）
- 付与日数の決定: 勤続年数に応じた労基法テーブル
- 勤続年数の起算: 入社日から付与日までの年数

### 失効

- 有効期間: 付与日から 2 年間
- 失効日: 付与年度の翌々年度末（3/31）
  - 例: 2026年4月付与 → 2028年3月31日に失効

### 消化順序

失効日（`expiry_date`）が早い付与分から消化する（FIFO）。

---

## 7. 月次集計への影響

既存の月次集計（`report` ドメイン）を修正:

- 「欠勤日数」の計算時に、承認済み（APPROVED / CANCEL_PENDING）の有給取得日を除外する
- 集計 SQL で `leave_requests` を LEFT JOIN し、該当日を営業日から除外

---

## 8. 営業日計算

一括申請の消化日数算出に使用。

- 営業日 = 平日（月〜金）
- 土日は除外する
- 祝日はスコープ外（考慮しない）
- 例: 7/14(月)〜7/18(金) → 5 営業日 = 5 日消化
- 例: 7/11(金)〜7/14(月) → 2 営業日 = 2 日消化（土日除外）

---

## 9. 設計判断まとめ

| 項目 | 決定 | 根拠 |
|------|------|------|
| 申請モデル | 1 申請 = 1 レコード（start〜end） | 一括申請を 1 承認で処理可能 |
| 残日数管理 | 付与テーブル + 消化計算 | 残日数カラムだとデータ不整合リスク |
| 残日数の引き当て | PENDING 分も含めて計算 | 二重申請による残日数超過を防止 |
| 消化順序 | expiry_date ASC（FIFO） | 繰越分（古い分）から消化の要件を満たす |
| 取り消しフロー | ステータス遷移で表現 | 別テーブルより単純。取り消し却下は APPROVED に戻す |
| 半日休の一括不可 | アプリ層バリデーション | 要件「一括申請時は全日休のみ」 |
| 同日午前+午後の別申請 | 不可（全日休に変更する） | 重複管理の複雑さを回避 |
| 一括申請の消化日数 | 営業日数（土日除外） | 土日に有給を消化する意味がない |
| 上長の自己承認 | 申請時に即 APPROVED | 承認操作の手間を省略 |
| 付与方式 | Flyway seed（初期データ） | デモ用。バッチ実装はスコープ外 |
