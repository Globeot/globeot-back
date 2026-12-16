# 관리자 성적 검수 API — 프론트 연동 가이드

- Base URL: `https://globetback.duckdns.org`
- 운영 배포 완료 (2026-12-13)
- 접근 권한: `users.role = ADMIN` 계정만 (현재 2명). 그 외 로그인 사용자는 **403 `ADMIN4031`**
- 인증: 기존과 동일하게 `Authorization: Bearer {accessToken}`

> ⚠️ 현재 "내가 관리자인지" 알려주는 API는 없습니다. 관리자 페이지 진입 시 목록 API를 호출해서 403이면 접근 불가 화면을 보여주세요.

---

## 공통 응답 형식

```json
// 성공
{ "isSuccess": true, "code": "COMMON200", "message": "요청에 성공했습니다.", "result": { ... } }

// 실패 (result 없음)
{ "isSuccess": false, "code": "ADMIN4031", "message": "관리자만 접근할 수 있습니다." }
```

### 시간 형식
모든 시각은 **UTC + `Z`** 로 내려갑니다. 예: `"2026-12-13T14:06:26Z"`, `"2026-12-13T14:06:26.123456Z"`
→ `new Date(value)` 로 파싱하면 브라우저가 KST로 자동 변환합니다.

---

## 1. 제출 목록 조회

```
GET /api/v1/admin/verifications
```

삭제되지 않은 전체 지원서를 **최신 제출순**으로 반환합니다. (페이지네이션 없음, 현재 약 90건)
대기/승인 탭 구분은 프론트에서 `status` 로 필터링해 주세요.

### 응답 `result` — `AdminSubmission[]`

```ts
type AdminSubmission = {
  id: number;                 // 지원서 id (approve/reject 경로에 사용)
  nickname: string | null;
  email: string | null;
  testType: "TOEFL_NEW" | "IELTS";
  semester: string;           // 지원 학기
  submittedAt: string;        // UTC ISO (Z)
  status: "pending" | "approved";
  gpaImageUrl: string;        // 학점 증빙 이미지 (S3)
  languageImageUrl: string;   // 어학 성적표 이미지 (S3)
  convertedScore: number | null; // pending 이면 null
  approvedAt: string | null;     // pending 이면 null. 관리자 페이지 이전에 승인된 일부 건도 null
};
```

> 이미지 URL에 한글·특수 공백이 들어간 파일명이 있습니다. `<img src>` 에 그대로 넣으면 대부분 동작하지만, 직접 fetch 할 경우 문제가 생기면 `encodeURI` 를 확인해 주세요.

---

## 2. 점수 등록 (승인)

```
POST /api/v1/admin/verifications/{id}/approve
Content-Type: application/json
```

### 요청 body

```json
{ "gpa": 3.92, "languageScore": 5.5 }
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `gpa` | number | **학점 원점수** (4.3 만점, 0.00 ~ 4.30) — 백분위 아님! |
| `languageScore` | number | 어학 원점수. TOEFL(개정) 1.0 ~ 6.0 / IELTS 6.0 ~ 9.0, **0.5 단위** |

- 백분위·환산점수는 **서버가 계산**합니다. 프론트에서 `gpaPercent`, `convertedScore` 를 보내도 무시됩니다.
  → 프론트 `score.ts` 의 환산 로직은 미리보기 용도로만 쓰고, 저장된 값은 응답값을 사용해 주세요.
- 어학 종류(TOEFL/IELTS)는 지원서에 저장된 `testType` 기준으로 서버가 판단합니다.
- 이미 승인된 건에 다시 호출하면 **새 점수로 덮어씁니다** (점수 수정 용도로 사용 가능). `approvedAt` 도 갱신됩니다.

### 응답 `result`

```ts
type AdminApproveResponse = {
  id: number;
  gpaPercent: number;      // 공식 환산표 백분위 (예: 97.0)
  languageScore: number;   // 보낸 원점수 그대로
  convertedScore: number;  // 최종 환산점수 (소수 둘째 자리)
  approvedAt: string;      // UTC ISO (Z)
};
```

### 환산 공식 (참고)

```
환산점수 = TOEFL(개정)점수 / 6 × 50 + 학점 백분위 / 2      (소수 둘째 자리 반올림)
```
- 학점 백분위: 이화여대 공식 환산표 (`gpaData.ts` 와 동일, 4.30 → 100.0 … 0.00 → 55.8)
- IELTS → TOEFL(개정): 9.0·8.5·8.0 → 6 / 7.5 → 5.5 / 7.0 → 5 / 6.5 → 4.5 / 6.0 → 4

예) 학점 3.95(백분위 97.0) + TOEFL 4.5 → 4.5/6×50 + 97.0/2 = **86.00**

---

## 3. 누락 처리 (반려)

```
POST /api/v1/admin/verifications/{id}/reject
Content-Type: application/json
```

### 요청 body

```json
{ "type": "gpa" }
```

| `type` | 의미 | 메일 문구 |
|---|---|---|
| `gpa` | 학업 성적 누락 | "첨부해주신 어학 성적은 정상적으로 확인되었습니다. 다만 학업 성적이 보이지 않아…" |
| `language` | 어학 성적표 누락 | "첨부해주신 학업 성적은 정상적으로 확인되었습니다. 다만 어학 성적이 보이지 않아…" |
| `both` | 둘 다 누락 | "제출해주신 서류에서 학업 성적과 어학 성적이 보이지 않아…" |

동작 순서:
1. 지원자에게 반려 안내 메일 발송 (제목: `[글로벗] 성적 인증 보완 요청`)
2. 지원서 **완전 삭제** → 지원자가 다시 제출할 수 있게 됨

- **되돌릴 수 없습니다.** 버튼 클릭 시 확인 모달을 꼭 띄워 주세요.
- 메일 발송이 실패하면 삭제하지 않고 `EMAIL5001` (500) 을 반환합니다 → 재시도 가능.

### 응답 `result`

```json
"반려 안내 메일을 보내고 지원서를 삭제했습니다."
```

성공 후에는 목록에서 해당 항목을 제거(또는 목록 재조회)해 주세요.

---

## 에러 코드

| HTTP | code | 상황 |
|---|---|---|
| 401 | `USER4004` | 토큰 없음/만료 |
| 403 | `ADMIN4031` | 관리자 계정이 아님 |
| 403 | - | 토큰 없이 호출 (Spring Security 기본 응답) |
| 400 | `COMMON400` | body 누락 (`gpa`, `languageScore`, `type` 중 빈 값) |
| 400 | `APPLICATION4008` | 점수 범위/단위 오류 (예: gpa 4.5, TOEFL 5.3, IELTS 5.5) |
| 400 | `APPLICATION4009` | `type` 이 `gpa` / `language` / `both` 가 아님 |
| 404 | `APPLICATION4006` | 없는(또는 이미 반려·삭제된) 지원서 id |
| 500 | `EMAIL5001` | 반려 메일 발송 실패 (지원서는 그대로 남아 있음) |

---

## 연동 체크리스트

- [ ] approve 요청에 **학점 원점수**(`gpa`)를 보낸다 (백분위 X)
- [ ] approve 응답의 `gpaPercent` / `convertedScore` 를 화면에 반영한다
- [ ] reject 버튼 → 확인 모달 → `/reject` 호출 → 목록에서 제거
- [ ] 403 이면 관리자 페이지 접근 차단 화면
- [ ] 시간 표시는 `new Date()` 로 KST 변환
