import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

export const formatKRW = (amount: number): string =>
  new Intl.NumberFormat("ko-KR", {
    style: "currency",
    currency: "KRW",
  }).format(amount);

export const formatNumber = (num: number): string =>
  new Intl.NumberFormat("ko-KR").format(num);

export const formatDate = (dateStr: string): string => {
  const d = new Date(dateStr);
  return d.toLocaleDateString("ko-KR", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
};

export const formatPercent = (rate: number | null): string => {
  if (rate === null) return "-";
  return `${rate >= 0 ? "+" : ""}${rate.toFixed(2)}%`;
};
