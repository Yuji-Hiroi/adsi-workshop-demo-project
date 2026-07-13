import { apiClient } from "@/lib/api-client";

export type LeaveType = "FULL_DAY" | "AM_HALF" | "PM_HALF";
export type LeaveRequestStatus =
  | "PENDING"
  | "APPROVED"
  | "REJECTED"
  | "WITHDRAWN"
  | "CANCEL_PENDING"
  | "CANCELLED";

export interface LeaveRequestResponse {
  id: string;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  consumedDays: number;
  reason: string;
  status: LeaveRequestStatus;
  approverName: string | null;
  createdAt: string;
}

export interface PendingLeaveResponse {
  id: string;
  requesterId: string;
  requesterName: string;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  consumedDays: number;
  reason: string;
  status: LeaveRequestStatus;
  createdAt: string;
}

export interface LeaveBalanceResponse {
  totalGrantedDays: number;
  usedDays: number;
  remainingDays: number;
  expiringDays: number;
  grants: GrantDetail[];
}

export interface GrantDetail {
  fiscalYear: number;
  grantedDays: number;
  remainingDays: number;
  grantDate: string;
  expiryDate: string;
}

export interface LeaveBalanceAllResponse {
  balances: EmployeeBalance[];
}

export interface EmployeeBalance {
  employeeId: string;
  employeeName: string;
  departmentName: string;
  totalGrantedDays: number;
  usedDays: number;
  remainingDays: number;
}

export interface LeaveRequestCreateRequest {
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  reason: string;
}

export function createLeaveRequest(
  employeeId: string,
  request: LeaveRequestCreateRequest,
): Promise<LeaveRequestResponse> {
  return apiClient.post<LeaveRequestResponse>(
    `/api/leaves?employeeId=${employeeId}`,
    request,
  );
}

export function fetchLeaveRequests(
  employeeId: string,
  status?: LeaveRequestStatus,
): Promise<LeaveRequestResponse[]> {
  const params = new URLSearchParams({ employeeId });
  if (status) {
    params.set("status", status);
  }
  return apiClient.get<LeaveRequestResponse[]>(`/api/leaves?${params.toString()}`);
}

export function fetchPendingLeaves(
  managerId: string,
): Promise<PendingLeaveResponse[]> {
  return apiClient.get<PendingLeaveResponse[]>(
    `/api/leaves/pending?managerId=${managerId}`,
  );
}

export function approveLeave(
  id: string,
  approverId: string,
  version: number,
): Promise<LeaveRequestResponse> {
  return apiClient.patch<LeaveRequestResponse>(
    `/api/leaves/${id}/approve?approverId=${approverId}&version=${version}`,
  );
}

export function rejectLeave(
  id: string,
  approverId: string,
  reason: string,
  version: number,
): Promise<LeaveRequestResponse> {
  return apiClient.patch<LeaveRequestResponse>(
    `/api/leaves/${id}/reject?approverId=${approverId}&version=${version}`,
    { reason },
  );
}

export function withdrawLeave(
  id: string,
  requesterId: string,
  version: number,
): Promise<LeaveRequestResponse> {
  return apiClient.patch<LeaveRequestResponse>(
    `/api/leaves/${id}/withdraw?requesterId=${requesterId}&version=${version}`,
  );
}

export function cancelLeave(
  id: string,
  requesterId: string,
  version: number,
): Promise<LeaveRequestResponse> {
  return apiClient.patch<LeaveRequestResponse>(
    `/api/leaves/${id}/cancel?requesterId=${requesterId}&version=${version}`,
  );
}

export function approveCancelLeave(
  id: string,
  approverId: string,
  version: number,
): Promise<LeaveRequestResponse> {
  return apiClient.patch<LeaveRequestResponse>(
    `/api/leaves/${id}/approve-cancel?approverId=${approverId}&version=${version}`,
  );
}

export function rejectCancelLeave(
  id: string,
  approverId: string,
  version: number,
): Promise<LeaveRequestResponse> {
  return apiClient.patch<LeaveRequestResponse>(
    `/api/leaves/${id}/reject-cancel?approverId=${approverId}&version=${version}`,
  );
}

export function fetchLeaveBalance(
  employeeId: string,
): Promise<LeaveBalanceResponse> {
  return apiClient.get<LeaveBalanceResponse>(
    `/api/leaves/balance?employeeId=${employeeId}`,
  );
}

export function fetchAllLeaveBalances(
  departmentId?: string,
): Promise<LeaveBalanceAllResponse> {
  const params = new URLSearchParams();
  if (departmentId) {
    params.set("departmentId", departmentId);
  }
  const query = params.toString();
  return apiClient.get<LeaveBalanceAllResponse>(
    `/api/leaves/balance/all${query ? `?${query}` : ""}`,
  );
}
