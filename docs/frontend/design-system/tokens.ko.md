# 컬러 및 타이포그래피 토큰 정의서

🌐 [English](./tokens.md) | **한국어**

> **구현 상황: 작업 진행 중 (WIP)** — 프론트엔드 프로젝트는 이 레포지토리 내부에 공존하여 구현될 예정입니다.  
> 기술 사양: Tailwind CSS v4 및 CSS Custom Properties 표준 변수 사용

---

## 컬러 팔레트 (Color Palette)

```css
:root {
  /* 브랜드 대표 색상 (Brand Colors) */
  --color-primary-50:  #eff6ff;
  --color-primary-100: #dbeafe;
  --color-primary-500: #3b82f6;  /* 메인 포인트 컬러 */
  --color-primary-600: #2563eb;  /* 마우스 호버(Hover) 시 */
  --color-primary-700: #1d4ed8;  /* 마우스 클릭 활성(Active) 시 */

  /* 무채색 계열 (Neutral Colors) */
  --color-gray-50:  #f9fafb;
  --color-gray-100: #f3f4f6;
  --color-gray-200: #e5e7eb;
  --color-gray-500: #6b7280;
  --color-gray-700: #374151;
  --color-gray-900: #111827;

  /* 의미론적 시스템 컬러 (Semantic Colors) */
  --color-success: #22c55e;
  --color-warning: #f59e0b;
  --color-error:   #ef4444;
  --color-info:    #3b82f6;

  /* 매칭 신뢰 점수 색상 스케일 (Match Score Colors) */
  --color-match-strong:  #16a34a;  /* 85점 이상 (강력 추천) */
  --color-match-good:    #65a30d;  /* 70점 ~ 84점 (추천) */
  --color-match-medium:  #ca8a04;  /* 50점 ~ 69점 (보통) */
  --color-match-weak:    #9ca3af;  /* 50점 미만 (낮음) */
}
```

---

## 타이포그래피 (Typography)

```css
:root {
  --font-sans: 'Pretendard', 'Inter', system-ui, sans-serif;
  --font-mono: 'JetBrains Mono', 'Fira Code', monospace;

  /* 글자 크기 스케일 (Scale) */
  --text-xs:   0.75rem;   /* 12px */
  --text-sm:   0.875rem;  /* 14px */
  --text-base: 1rem;      /* 16px */
  --text-lg:   1.125rem;  /* 18px */
  --text-xl:   1.25rem;   /* 20px */
  --text-2xl:  1.5rem;    /* 24px */
  --text-3xl:  1.875rem;  /* 30px */
}
```

---

## 간격 및 모서리 둥글기 (Spacing & Border Radius)

```css
:root {
  --radius-sm: 0.25rem;   /* 4px  — 배지(Badge), 태그(Tag) */
  --radius-md: 0.5rem;    /* 8px  — 버튼(Button), 입력창(Input) */
  --radius-lg: 0.75rem;   /* 12px — 카드(Card) 아이템 */
  --radius-xl: 1rem;      /* 16px — 팝업 모달(Modal) 창 */
}
```

---

[◀ 이전 (상태 관리 명세)](../architecture/state.ko.md) | [다음 (공통 UI 컴포넌트 명세) ▶](components.ko.md)
