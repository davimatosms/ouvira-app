import { SPEAKERS } from "@/lib/tokens";

export function SpeakerDots({ count }: { count: number }) {
  return (
    <span className="flex -space-x-1.5" aria-hidden>
      {Array.from({ length: Math.min(count, 5) }, (_, i) => (
        <span key={i} className="size-5 rounded-full ring-2 ring-white" style={{ background: SPEAKERS[i % 6] }} />
      ))}
    </span>
  );
}
