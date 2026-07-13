"use client";

import { useState } from "react";
import {
  usePendingLeaves,
  useApproveLeave,
  useRejectLeave,
  useApproveCancelLeave,
  useRejectCancelLeave,
} from "./useLeaves";

const LEAVE_TYPE_LABELS = {
  FULL_DAY: "全日",
  AM_HALF: "午前休",
  PM_HALF: "午後休",
};

export function PendingLeaveList() {
  const { data: pending, isLoading } = usePendingLeaves();
  const approveLeave = useApproveLeave();
  const rejectLeave = useRejectLeave();
  const approveCancelLeave = useApproveCancelLeave();
  const rejectCancelLeave = useRejectCancelLeave();

  const [rejectReason, setRejectReason] = useState("");
  const [rejectingId, setRejectingId] = useState<string | null>(null);

  if (isLoading) return <div className="animate-pulse h-32 bg-gray-100 rounded-lg" />;
  if (!pending || pending.length === 0) {
    return <p className="text-sm text-gray-500">承認待ちの申請はありません</p>;
  }

  return (
    <div className="rounded-lg border bg-white shadow-sm overflow-hidden">
      <table className="w-full text-sm">
        <thead className="bg-gray-50 border-b">
          <tr>
            <th className="px-4 py-2 text-left font-medium text-gray-600">申請者</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">期間</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">種別</th>
            <th className="px-4 py-2 text-right font-medium text-gray-600">日数</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">理由</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">状態</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">操作</th>
          </tr>
        </thead>
        <tbody className="divide-y">
          {pending.map((req) => (
            <tr key={req.id}>
              <td className="px-4 py-2">{req.requesterName}</td>
              <td className="px-4 py-2">
                {req.startDate === req.endDate
                  ? req.startDate
                  : `${req.startDate} 〜 ${req.endDate}`}
              </td>
              <td className="px-4 py-2">{LEAVE_TYPE_LABELS[req.leaveType]}</td>
              <td className="px-4 py-2 text-right">{req.consumedDays}</td>
              <td className="px-4 py-2 max-w-[200px] truncate">{req.reason}</td>
              <td className="px-4 py-2">
                <span className="inline-block rounded px-2 py-0.5 text-xs font-medium bg-yellow-100 text-yellow-800">
                  {req.status === "CANCEL_PENDING" ? "取り消し申請中" : "申請中"}
                </span>
              </td>
              <td className="px-4 py-2 space-x-2">
                {req.status === "PENDING" && (
                  <>
                    <button
                      onClick={() => approveLeave.mutate({ id: req.id, version: 0 })}
                      className="text-xs text-green-600 hover:underline"
                    >
                      承認
                    </button>
                    <button
                      onClick={() => setRejectingId(req.id)}
                      className="text-xs text-red-600 hover:underline"
                    >
                      却下
                    </button>
                  </>
                )}
                {req.status === "CANCEL_PENDING" && (
                  <>
                    <button
                      onClick={() => approveCancelLeave.mutate({ id: req.id, version: 0 })}
                      className="text-xs text-green-600 hover:underline"
                    >
                      取消承認
                    </button>
                    <button
                      onClick={() => rejectCancelLeave.mutate({ id: req.id, version: 0 })}
                      className="text-xs text-red-600 hover:underline"
                    >
                      取消却下
                    </button>
                  </>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {rejectingId && (
        <div className="border-t p-4 bg-gray-50">
          <div className="flex gap-2">
            <input
              type="text"
              value={rejectReason}
              onChange={(e) => setRejectReason(e.target.value)}
              placeholder="却下理由を入力"
              className="flex-1 rounded border px-3 py-1 text-sm"
            />
            <button
              onClick={() => {
                rejectLeave.mutate({ id: rejectingId, reason: rejectReason, version: 0 });
                setRejectingId(null);
                setRejectReason("");
              }}
              disabled={!rejectReason}
              className="rounded bg-red-600 px-3 py-1 text-xs text-white hover:bg-red-700 disabled:opacity-50"
            >
              却下確定
            </button>
            <button
              onClick={() => { setRejectingId(null); setRejectReason(""); }}
              className="rounded border px-3 py-1 text-xs text-gray-600 hover:bg-gray-100"
            >
              キャンセル
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
