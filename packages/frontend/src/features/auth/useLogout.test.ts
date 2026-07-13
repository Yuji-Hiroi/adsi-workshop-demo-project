import { beforeEach, describe, expect, it, vi } from "vitest";

const mockPush = vi.fn();
const mockClear = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: mockPush }),
}));

vi.mock("@tanstack/react-query", () => ({
  useQueryClient: () => ({ clear: mockClear }),
  useMutation: (opts: { mutationFn: () => Promise<void>; onSuccess: () => void }) => {
    return {
      mutate: () => {
        opts.onSuccess();
      },
      isPending: false,
    };
  },
  useQuery: () => ({ data: null, isLoading: false, isSuccess: false }),
}));

vi.mock("./auth-api", () => ({
  logout: () => Promise.resolve(),
  fetchCurrentUser: () => Promise.resolve(null),
}));

import { useLogout } from "./useAuth";

describe("useLogout", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("ログアウト成功後、queryClient.clear()でコンポーネントが再レンダリングされても遷移が実行される", () => {
    // queryClient.clear() が React の再レンダリングを引き起こす状況をシミュレート:
    // clear() 内で router.push をブロックするような副作用が起きないことを検証
    mockClear.mockImplementation(() => {
      // 実際の環境では clear() が useAuth の query を無効化し、
      // layout が return null → コンポーネントツリーが破棄される。
      // router.push が clear() の後に呼ばれても、
      // Next.js のナビゲーションが完了しない可能性がある。
    });

    const result = useLogout();
    result.mutate();

    // router.push が queryClient.clear() の後に呼ばれること
    expect(mockClear).toHaveBeenCalled();
    expect(mockPush).toHaveBeenCalledWith("/login");

    // 重要: router.push は queryClient.clear() より後に呼ばれるため、
    // clear() による再レンダリングが先に処理され、router.push のナビゲーションが
    // 完了しない可能性がある。
    // 修正後は window.location.href でハードリダイレクトするか、
    // router.push を clear() より先に呼ぶことで遷移を確実にする。
    const clearCallOrder = mockClear.mock.invocationCallOrder[0];
    const pushCallOrder = mockPush.mock.invocationCallOrder[0];

    // 現状: clear() が先、push が後 → 遷移が不安定
    // 修正後の期待: push (またはハードリダイレクト) が clear() より先に呼ばれる
    expect(pushCallOrder).toBeLessThan(clearCallOrder);
  });
});
