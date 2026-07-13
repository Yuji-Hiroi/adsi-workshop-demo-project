import { render, screen } from "@testing-library/react";
import { createElement } from "react";
import { type Mock, beforeEach, describe, expect, it, vi } from "vitest";
import { useClockIn, useClockOut, useTodayStatus } from "./useAttendance";
import { ClockButtons } from "./ClockButtons";

vi.mock("./useAttendance", () => ({
  useTodayStatus: vi.fn(),
  useClockIn: vi.fn(),
  useClockOut: vi.fn(),
}));

vi.mock("@/components/ui/skeleton", () => ({
  Skeleton: (props: Record<string, unknown>) =>
    createElement("div", { "data-testid": "skeleton", ...props }),
}));

vi.mock("lucide-react", () => ({
  LogIn: () => createElement("span", null, "LogIn"),
  LogOut: () => createElement("span", null, "LogOut"),
}));

const mockClockInMutate = vi.fn();
const mockClockOutMutate = vi.fn();

function setupMocks(status: "NOT_CLOCKED_IN" | "CLOCKED_IN" | "CLOCKED_OUT") {
  const records =
    status === "NOT_CLOCKED_IN"
      ? []
      : [{ id: "1", clockIn: "2025-01-15T00:00:00Z", clockOut: status === "CLOCKED_OUT" ? "2025-01-15T09:00:00Z" : null }];

  (useTodayStatus as Mock).mockReturnValue({
    data: { status, records },
    isLoading: false,
  });

  (useClockIn as Mock).mockReturnValue({
    mutate: mockClockInMutate,
    isPending: false,
  });

  (useClockOut as Mock).mockReturnValue({
    mutate: mockClockOutMutate,
    isPending: false,
  });
}

function getClockInButton() {
  const buttons = screen.getAllByRole("button");
  return buttons[0];
}

function getClockOutButton() {
  const buttons = screen.getAllByRole("button");
  return buttons[1];
}

describe("ClockButtons", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("出勤中（CLOCKED_IN）のとき、出勤ボタンが無効になる", () => {
    setupMocks("CLOCKED_IN");
    render(createElement(ClockButtons));

    expect(getClockInButton()).toBeDisabled();
  });

  it("出勤中（CLOCKED_IN）のとき、退勤ボタンが有効になる", () => {
    setupMocks("CLOCKED_IN");
    render(createElement(ClockButtons));

    expect(getClockOutButton()).toBeEnabled();
  });
});
