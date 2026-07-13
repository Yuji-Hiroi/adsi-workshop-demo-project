# 有給休暇申請機能 — 作業分割

設計書（`docs/feature-2/design.md`）をもとに分割。

---

## 依存関係図

```
既存基盤（employees テーブル・Employee Entity・認証）
    │
    ▼
Phase A: インターフェース定義
  - Flyway V6（leave_grants）、V7（leave_requests）
  - Entity: LeaveGrant, LeaveRequest
  - Enum: LeaveType, LeaveRequestStatus
  - Service interface: LeaveService, LeaveGrantService
  - DTO record 定義
    │
    ▼
Phase B: 実装（Unit 並列）
    │
    ├────────────────────┐
    ▼                    ▼
  Unit LEAVE-A         Unit LEAVE-B
  付与・残日数管理      申請・承認フロー
    │                    │
    └────────┬───────────┘
             ▼
Phase C: 統合
  Unit LEAVE-C
  月次集計連携 + Frontend + 統合テスト
```

---

## Unit 一覧

| Unit | 名称 | Phase | 依存 | 主な機能 |
|------|------|-------|------|----------|
| LEAVE-A | 付与・残日数管理 | B | employees | LeaveGrant CRUD、残日数計算、営業日計算 |
| LEAVE-B | 申請・承認フロー | B | employees, LEAVE-A (interface) | LeaveRequest CRUD、承認/却下/取り下げ/取り消し |
| LEAVE-C | 統合・Frontend | C | LEAVE-A, LEAVE-B | 月次集計連携、Frontend 画面、統合テスト |

---

## Phase A: インターフェース定義

Phase B の並列化のために先に定義するもの。

| カテゴリ | 対象 | 備考 |
|---------|------|------|
| Flyway | V6（leave_grants）、V7（leave_requests） | FK 依存順 |
| Entity | LeaveGrant, LeaveRequest | フィールド定義のみ |
| Enum | LeaveType, LeaveRequestStatus | 複数 Unit で共有 |
| Service interface | LeaveGrantService, LeaveService | 並列実装時のモック用 |
| DTO record | 全 Request/Response の record 定義 | API 契約の確定 |
| Utility | BusinessDayCalculator（営業日計算） | LEAVE-A, LEAVE-B 両方が使う |

---

## Phase B: 並列実装

### Unit LEAVE-A: 付与・残日数管理

**責務**: 有給の付与記録と残日数の算出

**ユーザーストーリー**:
- LEAVE-11: 自分の有給残日数を確認できる
- LEAVE-12: 全社員の有給残日数を一覧で確認できる

**テーブル**: leave_grants

**API**:
- `GET /api/leaves/balance` — 自分の残日数
- `GET /api/leaves/balance/all` — 全社員の残日数一覧（管理者）

**実装内容**:
- LeaveGrantRepository + テスト
- LeaveGrantService: 残日数計算（有効な付与 − 消化済み − PENDING）
- BusinessDayCalculator: 営業日数算出ユーティリティ
- Controller + WebMvcTest
- Flyway seed: デモ用付与データ

**テスト観点**:
- 繰越分から先に消化される（FIFO by expiry_date）
- 失効済みの付与は計算に含まれない
- PENDING 分も仮引き当てされる
- 付与がない社員は残日数 0

---

### Unit LEAVE-B: 申請・承認フロー

**責務**: 有給申請の作成・ステータス遷移・承認フロー

**ユーザーストーリー**:
- LEAVE-01: 有給休暇（全日休）を申請できる
- LEAVE-02: 有給休暇（半日休）を申請できる
- LEAVE-03: 複数日をまとめて一括申請できる
- LEAVE-04: 申請には理由の入力が必要
- LEAVE-05: 過去日への遡及申請ができる
- LEAVE-06: 自部署メンバーの有給申請を一覧で確認できる
- LEAVE-07: 自部署メンバーの有給申請を承認または却下できる
- LEAVE-08: 承認前の申請を取り下げできる
- LEAVE-09: 承認後の有給を取り消し申請できる
- LEAVE-10: 取り消し申請を承認または却下できる
- LEAVE-13: 自分の申請状況を確認できる

**テーブル**: leave_requests

**API**:
- `POST /api/leaves` — 有給申請
- `GET /api/leaves` — 自分の申請一覧
- `PATCH /api/leaves/{id}/withdraw` — 取り下げ
- `PATCH /api/leaves/{id}/cancel` — 取り消し申請
- `GET /api/leaves/pending` — 承認待ち一覧（上長）
- `PATCH /api/leaves/{id}/approve` — 承認
- `PATCH /api/leaves/{id}/reject` — 却下
- `PATCH /api/leaves/{id}/approve-cancel` — 取り消し承認
- `PATCH /api/leaves/{id}/reject-cancel` — 取り消し却下

**実装内容**:
- LeaveRequestRepository + テスト
- LeaveService: 申請作成・ステータス遷移・バリデーション
- Controller + WebMvcTest
- 残日数チェックは LeaveGrantService の interface をモックして実装

**テスト観点**:
- ステータス遷移が正しい（不正な遷移はエラー）
- 上長の自己承認（即 APPROVED）
- 一括申請の消化日数が営業日数で計算される
- 半日休の一括申請不可バリデーション
- 同日の重複申請チェック（午前+午後の別申請不可）
- 残日数不足時のエラー（PENDING 分含む）
- 楽観ロックの競合制御
- 他人の申請への操作は 403

---

## Phase C: 統合

### Unit LEAVE-C: 統合・Frontend

**責務**: 画面実装、月次集計への有給連携、統合テスト

**ユーザーストーリー**: 全 LEAVE ストーリーの画面実装 + 月次集計連携

**実装内容**:

Frontend:
- 有給申請フォーム（全日/半日切替、日付範囲選択）
- 申請一覧画面（ステータス表示、取り下げ/取り消しボタン）
- 承認待ち一覧（上長用、承認/却下ボタン）
- 残日数表示コンポーネント
- 管理者用: 全社員残日数一覧

Backend 連携:
- 月次集計の欠勤日数計算に有給取得日を除外するロジック追加
- SecurityFilterChain に `/api/leaves/**` の権限設定追加

テスト:
- 統合テスト（@SpringBootTest）: 申請→承認→残日数反映の一連フロー
- Frontend コンポーネントテスト

---

## 実装順序まとめ

```
1. Phase A（〜0.5日）
   - Flyway V6, V7
   - Entity, Enum, Service interface, DTO
   - BusinessDayCalculator

2. Phase B（並列、各〜1日）
   - Unit LEAVE-A: 付与・残日数（TDD）
   - Unit LEAVE-B: 申請・承認（TDD）

3. Phase C（〜1日）
   - Unit LEAVE-C: Frontend + 月次集計連携 + 統合テスト
```

---

## Flyway マイグレーション

| バージョン | ファイル | Phase |
|-----------|---------|-------|
| V6 | `V6__create_leave_grants.sql` | A |
| V7 | `V7__create_leave_requests.sql` | A |
| V1001 | `V1001__seed_leave_grants.sql` | B (LEAVE-A) |
