"use client";

import { useRef } from "react";
import type { ClipboardEvent, KeyboardEvent } from "react";
import { cx } from "@/components/ui/primitives";

/** Seis caixinhas: digitar avança, apagar volta, colar preenche tudo. */
export function CodeInput({ value, onChange, onComplete, invalid, disabled }: { value: string; onChange: (v: string) => void; onComplete?: (v: string) => void; invalid?: boolean; disabled?: boolean }) {
  const refs = useRef<(HTMLInputElement | null)[]>([]);
  const digits = Array.from({ length: 6 }, (_, i) => value[i] ?? "");

  function set(next: string, focusAt: number) {
    onChange(next);
    refs.current[Math.min(5, focusAt)]?.focus();
    if (next.length === 6) onComplete?.(next);
  }

  function onKey(i: number, e: KeyboardEvent<HTMLInputElement>) {
    if (e.key === "Backspace") {
      e.preventDefault();
      if (digits[i]) set(value.slice(0, i) + value.slice(i + 1), i);
      else if (i > 0) set(value.slice(0, i - 1) + value.slice(i), i - 1);
    } else if (e.key === "ArrowLeft" && i > 0) refs.current[i - 1]?.focus();
    else if (e.key === "ArrowRight" && i < 5) refs.current[i + 1]?.focus();
  }

  function onInput(i: number, raw: string) {
    const d = raw.replace(/\D/g, "");
    if (!d) return;
    const next = (value.slice(0, i) + d + value.slice(i + 1)).slice(0, 6);
    set(next, i + d.length);
  }

  function onPaste(e: ClipboardEvent<HTMLInputElement>) {
    e.preventDefault();
    const d = e.clipboardData.getData("text").replace(/\D/g, "").slice(0, 6);
    if (d) set(d, d.length);
  }

  return (
    <div className="flex justify-between gap-2 sm:gap-3" role="group" aria-label="Código de 6 dígitos">
      {digits.map((d, i) => (
        <input
          key={i}
          ref={(el) => {
            refs.current[i] = el;
          }}
          value={d}
          inputMode="numeric"
          autoComplete={i === 0 ? "one-time-code" : "off"}
          maxLength={6}
          aria-label={`Dígito ${i + 1}`}
          aria-invalid={invalid || undefined}
          disabled={disabled}
          onChange={(e) => onInput(i, e.target.value)}
          onKeyDown={(e) => onKey(i, e)}
          onPaste={onPaste}
          onFocus={(e) => e.target.select()}
          className={cx("h-14 w-full min-w-0 rounded-2xl border bg-white text-center text-[24px] font-bold tabular-nums transition-colors focus:outline-none focus:ring-4 sm:h-16", invalid ? "border-[#B91C1C] focus:ring-[#FEE2E2]" : "border-line focus:border-terra focus:ring-terra-soft")}
        />
      ))}
    </div>
  );
}
