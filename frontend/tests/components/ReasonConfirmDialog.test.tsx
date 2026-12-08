import { fireEvent, render, screen } from "@testing-library/react";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import { ReasonConfirmDialog } from "@/components/admin/ReasonConfirmDialog";

function Harness({ onConfirm = vi.fn(async () => {}) }: { onConfirm?: (reason: string) => Promise<void> }) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button type="button" onClick={() => setOpen(true)}>Open dialog</button>
      {open && (
        <ReasonConfirmDialog
          title="Hide review"
          summary="Hide the review by Ann?"
          confirmLabel="Hide review"
          onCancel={() => setOpen(false)}
          onConfirm={onConfirm}
        />
      )}
    </>
  );
}

function open() {
  const trigger = screen.getByRole("button", { name: "Open dialog" });
  trigger.focus();
  fireEvent.click(trigger);
  return trigger;
}

describe("ReasonConfirmDialog (TC-095, NFR-006)", () => {
  it("is a labelled modal dialog that focuses the reason first", () => {
    render(<Harness />);
    open();
    const dialog = screen.getByRole("dialog", { name: "Hide review" });
    expect(dialog).toHaveAttribute("aria-modal", "true");
    expect(dialog).toHaveAccessibleDescription("Hide the review by Ann?");
    expect(screen.getByLabelText("Reason (required)")).toHaveFocus();
  });

  it("keeps Tab and Shift+Tab inside the dialog, including the focus guards", () => {
    render(<Harness />);
    open();
    const reason = screen.getByLabelText("Reason (required)");
    fireEvent.change(reason, { target: { value: "Abusive" } });
    const confirm = screen.getByRole("button", { name: "Hide review" });
    const dialog = screen.getByRole("dialog");

    confirm.focus();
    fireEvent.keyDown(window, { key: "Tab" });
    expect(reason).toHaveFocus();
    fireEvent.keyDown(window, { key: "Tab", shiftKey: true });
    expect(confirm).toHaveFocus();
    for (let i = 0; i < 6; i++) {
      fireEvent.keyDown(window, { key: "Tab", shiftKey: i % 2 === 0 });
      expect(dialog.contains(document.activeElement)).toBe(true);
    }
    // Focus that escapes to a guard (e.g. from browser chrome) is sent back to the opposite edge.
    const guards = dialog.querySelectorAll<HTMLElement>("[data-focus-guard]");
    guards[0].focus();
    expect(confirm).toHaveFocus();
    guards[1].focus();
    expect(reason).toHaveFocus();
  });

  it("enables Confirm only for a trimmed 1–500 character reason, with linked counter and error", () => {
    render(<Harness />);
    open();
    const reason = screen.getByLabelText("Reason (required)");
    const confirm = screen.getByRole("button", { name: "Hide review" });
    expect(confirm).toBeDisabled();

    fireEvent.change(reason, { target: { value: "   " } });
    expect(confirm).toBeDisabled();
    expect(reason).toHaveAttribute("aria-invalid", "true");
    expect(reason).toHaveAccessibleDescription(/0 \/ 500 characters.*Enter a reason\./);

    fireEvent.change(reason, { target: { value: "x" } });
    expect(confirm).toBeEnabled();
    expect(reason).toHaveAccessibleDescription("1 / 500 characters");

    fireEvent.change(reason, { target: { value: "y".repeat(500) } });
    expect(confirm).toBeEnabled();

    fireEvent.change(reason, { target: { value: "z".repeat(501) } });
    expect(confirm).toBeDisabled();
    expect(reason).toHaveAccessibleDescription(/501 \/ 500 characters.*Reason must be 500 characters or fewer\./);
  });

  it("closes on Escape and returns focus to the trigger", () => {
    render(<Harness />);
    const trigger = open();
    fireEvent.keyDown(window, { key: "Escape" });
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(trigger).toHaveFocus();
  });

  it("sends the trimmed reason and keeps server errors inside the dialog", async () => {
    const onConfirm = vi.fn(async () => {
      throw new Error("The review already has this visibility");
    });
    render(<Harness onConfirm={onConfirm} />);
    open();
    fireEvent.change(screen.getByLabelText("Reason (required)"), { target: { value: "  Abusive  " } });
    fireEvent.click(screen.getByRole("button", { name: "Hide review" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("The review already has this visibility");
    expect(onConfirm).toHaveBeenCalledWith("Abusive");
    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });
});
