"use client";

import { useLeaveBalance } from "./useLeaves";

export function LeaveBalanceCard() {
  const { data: balance, isLoading } = useLeaveBalance();

  if (isLoading) return <div className="animate-pulse h-24 bg-gray-100 rounded-lg" />;
  if (!balance) return null;

  return (
    <div className="rounded-lg border bg-white p-4 shadow-sm">
      <h3 className="text-sm font-medium text-gray-500 mb-2">有給残日数</h3>
      <div className="flex items-baseline gap-2">
        <span className="text-3xl font-bold text-blue-600">
          {balance.remainingDays}
        </span>
        <span className="text-sm text-gray-500">/ {balance.totalGrantedDays} 日</span>
      </div>
      <div className="mt-2 flex gap-4 text-xs text-gray-500">
        <span>消化済み: {balance.usedDays} 日</span>
        {balance.expiringDays > 0 && (
          <span className="text-orange-500">
            今年度末失効: {balance.expiringDays} 日
          </span>
        )}
      </div>
      {balance.grants.length > 0 && (
        <div className="mt-3 border-t pt-2">
          <table className="w-full text-xs">
            <thead>
              <tr className="text-gray-400">
                <th className="text-left font-normal">年度</th>
                <th className="text-right font-normal">付与</th>
                <th className="text-right font-normal">残</th>
                <th className="text-right font-normal">失効日</th>
              </tr>
            </thead>
            <tbody>
              {balance.grants.map((grant) => (
                <tr key={grant.fiscalYear} className="text-gray-600">
                  <td>{grant.fiscalYear}</td>
                  <td className="text-right">{grant.grantedDays}</td>
                  <td className="text-right">{grant.remainingDays}</td>
                  <td className="text-right">{grant.expiryDate}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
