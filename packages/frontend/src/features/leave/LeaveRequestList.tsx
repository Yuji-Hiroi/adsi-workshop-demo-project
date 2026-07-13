"use client";

import { useLeaveRequests, useWithdrawLeave, useCancelLeave } from "./useLeaves";
import type { LeaveRequestStatus } from "./leave-api";

const STATUS_LABELS: Record<LeaveRequestStatus, string> = {
  PENDING: "申請中",
  APPROVED: "承認済み",
  REJECTED: "却下",
  WITHDRAWN: "取り下げ済み",
  CANCEL_PENDING: "取り消し申請中",
  CANCELLED: "取り消し済み",
};

const STATUS_COLORS: Record<LeaveRequestStatus, string> = {
  PENDING: "bg-yellow-100 text-yellow-800",
  APPROVED: "bg-green-100 text-green-800",
  REJECTED: "bg-red-100 text-red-800",
  WITHDRAWN: "bg-gray-100 text-gray-800",
  CANCEL_PENDING: "bg-orange-100 text-orange-800",
  CANCELLED: "bg-gray-100 text-gray-800",
};

const LEAVE_TYPE_LABELS = {
  FULL_DAY: "全日",
  AM_HALF: "午前休",
  PM_HALF: "午後休",
};

export function LeaveRequestList() {
  const { data: requests, isLoading } = useLeaveRequests();
  const withdrawLeave = useWithdrawLeave();
  const cancelLeave = useCancelLeave();

  if (isLoading) return <div className="animate-pulse h-32 bg-gray-100 rounded-lg" />;
  if (!requests || requests.length === 0) {
    return <p className="text-sm text-gray-500">有給申請はありません</p>;
  }

  return (
    <div className="rounded-lg border bg-white shadow-sm overflow-hidden">
      <table className="w-full text-sm">
        <thead className="bg-gray-50 border-b">
          <tr>
            <th className="px-4 py-2 text-left font-medium text-gray-600">期間</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">種別</th>
            <th className="px-4 py-2 text-right font-medium text-gray-600">日数</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">理由</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">状態</th>
            <th className="px-4 py-2 text-left font-medium text-gray-600">操作</th>
          </tr>
        </thead>
        <tbody className="divide-y">
          {requests.map((req) => (
            <tr key={req.id}>
              <td className="px-4 py-2">
                {req.startDate === req.endDate
                  ? req.startDate
                  : `${req.startDate} 〜 ${req.endDate}`}
              </td>
              <td className="px-4 py-2">{LEAVE_TYPE_LABELS[req.leaveType]}</td>
              <td className="px-4 py-2 text-right">{req.consumedDays}</td>
              <td className="px-4 py-2 max-w-[200px] truncate">{req.reason}</td>
              <td className="px-4 py-2">
                <span className={`inline-block rounded px-2 py-0.5 text-xs font-medium ${STATUS_COLORS[req.status]}`}>
                  {STATUS_LABELS[req.status]}
                </span>
              </td>
              <td className="px-4 py-2">
                {req.status === "PENDING" && (
                  <button
                    onClick={() => withdrawLeave.mutate({ id: req.id, version: 0 })}
                    className="text-xs text-red-600 hover:underline"
                  >
                    取り下げ
                  </button>
                )}
                {req.status === "APPROVED" && (
                  <button
                    onClick={() => cancelLeave.mutate({ id: req.id, version: 0 })}
                    className="text-xs text-orange-600 hover:underline"
                  >
                    取り消し申請
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
