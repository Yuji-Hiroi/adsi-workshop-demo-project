"use client";

import { useAuth } from "@/features/auth/useAuth";
import { LeaveBalanceCard } from "@/features/leave/LeaveBalanceCard";
import { LeaveRequestForm } from "@/features/leave/LeaveRequestForm";
import { LeaveRequestList } from "@/features/leave/LeaveRequestList";
import { PendingLeaveList } from "@/features/leave/PendingLeaveList";

export default function LeavesPage() {
  const { user } = useAuth();

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">有給休暇</h1>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-1 space-y-4">
          <LeaveBalanceCard />
          <LeaveRequestForm />
        </div>
        <div className="lg:col-span-2 space-y-6">
          <section>
            <h2 className="text-lg font-semibold mb-3">申請一覧</h2>
            <LeaveRequestList />
          </section>

          {user?.isManager && (
            <section>
              <h2 className="text-lg font-semibold mb-3">承認待ち（部署メンバー）</h2>
              <PendingLeaveList />
            </section>
          )}
        </div>
      </div>
    </div>
  );
}
