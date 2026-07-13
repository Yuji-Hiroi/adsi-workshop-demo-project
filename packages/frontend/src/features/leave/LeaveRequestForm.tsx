"use client";

import { useState } from "react";
import { useCreateLeave } from "./useLeaves";
import type { LeaveType } from "./leave-api";

export function LeaveRequestForm() {
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [leaveType, setLeaveType] = useState<LeaveType>("FULL_DAY");
  const [reason, setReason] = useState("");

  const createLeave = useCreateLeave();

  const isBulk = startDate && endDate && startDate !== endDate;

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    createLeave.mutate(
      {
        startDate,
        endDate: endDate || startDate,
        leaveType,
        reason,
      },
      {
        onSuccess: () => {
          setStartDate("");
          setEndDate("");
          setLeaveType("FULL_DAY");
          setReason("");
        },
      },
    );
  }

  return (
    <form onSubmit={handleSubmit} className="rounded-lg border bg-white p-4 shadow-sm space-y-4">
      <h3 className="font-medium">有給休暇申請</h3>

      <div className="grid grid-cols-2 gap-4">
        <div>
          <label className="block text-sm text-gray-600 mb-1">開始日</label>
          <input
            type="date"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
            className="w-full rounded border px-3 py-2 text-sm"
            required
          />
        </div>
        <div>
          <label className="block text-sm text-gray-600 mb-1">終了日</label>
          <input
            type="date"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
            className="w-full rounded border px-3 py-2 text-sm"
            min={startDate}
          />
        </div>
      </div>

      <div>
        <label className="block text-sm text-gray-600 mb-1">種別</label>
        <select
          value={leaveType}
          onChange={(e) => setLeaveType(e.target.value as LeaveType)}
          className="w-full rounded border px-3 py-2 text-sm"
          disabled={!!isBulk}
        >
          <option value="FULL_DAY">全日休</option>
          <option value="AM_HALF" disabled={!!isBulk}>午前休（〜13:45）</option>
          <option value="PM_HALF" disabled={!!isBulk}>午後休（13:45〜）</option>
        </select>
        {isBulk && (
          <p className="text-xs text-gray-400 mt-1">一括申請は全日休のみ</p>
        )}
      </div>

      <div>
        <label className="block text-sm text-gray-600 mb-1">理由</label>
        <textarea
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className="w-full rounded border px-3 py-2 text-sm"
          rows={2}
          maxLength={500}
          required
          placeholder="申請理由を入力"
        />
      </div>

      <button
        type="submit"
        disabled={createLeave.isPending || !startDate || !reason}
        className="w-full rounded bg-blue-600 px-4 py-2 text-sm text-white hover:bg-blue-700 disabled:opacity-50"
      >
        {createLeave.isPending ? "送信中..." : "申請する"}
      </button>
    </form>
  );
}
