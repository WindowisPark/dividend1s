"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/authStore";
import { Button } from "@/components/ui/button";
import Link from "next/link";

export default function HomePage() {
  const { isAuthenticated, hydrate } = useAuthStore();
  const router = useRouter();

  useEffect(() => {
    hydrate();
  }, [hydrate]);

  useEffect(() => {
    if (isAuthenticated) {
      router.push("/upload");
    }
  }, [isAuthenticated, router]);

  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center text-center">
      <h1 className="mb-4 text-4xl font-bold tracking-tight">
        <span className="text-primary-600">배당1초</span>
      </h1>
      <p className="mb-2 text-xl text-gray-600">
        NPL 배당금과 수익률을 1초 만에 계산
      </p>
      <p className="mb-8 max-w-md text-gray-500">
        등기부등본 PDF를 업로드하면 권리 분석부터 채권자별 배당 명세까지
        자동으로 계산합니다.
      </p>
      <div className="flex gap-3">
        <Link href="/signup">
          <Button size="lg">무료로 시작하기</Button>
        </Link>
        <Link href="/login">
          <Button variant="outline" size="lg">
            로그인
          </Button>
        </Link>
      </div>
    </div>
  );
}
