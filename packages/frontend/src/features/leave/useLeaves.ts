"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "@/components/Toast";
import { useAuth } from "@/features/auth/useAuth";
import {
  type LeaveRequestCreateRequest,
  type LeaveRequestStatus,
  approveLeave,
  approveCancelLeave,
  cancelLeave,
  createLeaveRequest,
  fetchAllLeaveBalances,
  fetchLeaveBalance,
  fetchLeaveRequests,
  fetchPendingLeaves,
  rejectLeave,
  rejectCancelLeave,
  withdrawLeave,
} from "./leave-api";

const LEAVES_KEY = ["leaves"] as const;
const PENDING_LEAVES_KEY = ["leaves", "pending"] as const;
const BALANCE_KEY = ["leaves", "balance"] as const;

export function useLeaveRequests(status?: LeaveRequestStatus) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...LEAVES_KEY, user?.id, status],
    queryFn: () => fetchLeaveRequests(user!.id, status),
    enabled: !!user?.id,
  });
}

export function useCreateLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: LeaveRequestCreateRequest) =>
      createLeaveRequest(user!.id, request),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("有給申請を送信しました");
    },
    onError: () => {
      toast.error("有給申請の送信に失敗しました");
    },
  });
}

export function usePendingLeaves() {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...PENDING_LEAVES_KEY, user?.id],
    queryFn: () => fetchPendingLeaves(user!.id),
    enabled: !!user?.isManager,
  });
}

export function useApproveLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      approveLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PENDING_LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("有給申請を承認しました");
    },
    onError: () => {
      toast.error("承認に失敗しました");
    },
  });
}

export function useRejectLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, reason, version }: { id: string; reason: string; version: number }) =>
      rejectLeave(id, user!.id, reason, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PENDING_LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      toast.success("有給申請を却下しました");
    },
    onError: () => {
      toast.error("却下に失敗しました");
    },
  });
}

export function useWithdrawLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      withdrawLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("有給申請を取り下げました");
    },
    onError: () => {
      toast.error("取り下げに失敗しました");
    },
  });
}

export function useCancelLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      cancelLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("取り消し申請を送信しました");
    },
    onError: () => {
      toast.error("取り消し申請に失敗しました");
    },
  });
}

export function useApproveCancelLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      approveCancelLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PENDING_LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("取り消しを承認しました");
    },
    onError: () => {
      toast.error("取り消し承認に失敗しました");
    },
  });
}

export function useRejectCancelLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      rejectCancelLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PENDING_LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      toast.success("取り消しを却下しました");
    },
    onError: () => {
      toast.error("取り消し却下に失敗しました");
    },
  });
}

export function useLeaveBalance() {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...BALANCE_KEY, user?.id],
    queryFn: () => fetchLeaveBalance(user!.id),
    enabled: !!user?.id,
  });
}

export function useAllLeaveBalances(departmentId?: string) {
  return useQuery({
    queryKey: [...BALANCE_KEY, "all", departmentId],
    queryFn: () => fetchAllLeaveBalances(departmentId),
  });
}
