# 지원서 관리자 페이지 + 인증 사진 비공개 전환 (설계안)

> 상태: **설계 검토 중 (코드 미작성)** — 팀 합의 후 구현 예정

## 1. 배경

- 지원서의 성적·어학 인증 사진(`applications.gpa_image_url`, `english_test_image_url`)은
  게시판 사진과 같은 S3 버킷 `globeot-images`에 저장된다.
- 이 버킷은 `PublicReadGetObject`(Principal `*`) 정책이라, **URL을 알면 누구나 열람 가능**하다.
  - 파일명에 UUID가 붙고 목록 조회(ListBucket)는 막혀 있어 외부에서 URL을 알아낼 방법은 사실상 없음.
  - 그러나 성적표는 민감 정보이므로 비공개가 맞다. (현재 지원서 77건, 인증 사진 154장)
- 현재 운영진은 **DB에서 사진 URL을 직접 열어 확인하고, DB에서 status를 수정**해 승인한다.
  → 사진을 비공개로 돌리면 이 방식이 막히므로, 운영진용 화면이 함께 필요하다.

## 2. 목표

1. 인증 사진은 외부에서 열람 불가 (서버만 접근)
2. 운영진은 웹 관리자 페이지에서 **대기 목록 확인 → 사진 확인 → 승인/반려**
3. 게시판·학교 사진은 지금처럼 공개 유지 (사용자 영향 없음)

## 3. 백엔드 변경안

### 3-1. 저장 위치 분리
- `S3Service`
  - `upload(file)` : 기존 그대로 (게시판 등 공개 이미지)
  - `uploadPrivate(file)` (신규) : 키 `private/applications/{UUID}.{ext}`
    - 원본 파일명을 키에 넣지 않음 (파일명에 실명이 들어간 경우가 있음)
  - `presign(key, Duration)` (신규) : 운영진 열람용 임시 URL (10분)
- `ApplicationService.createApplication` : 인증 사진은 `uploadPrivate` 사용

### 3-2. 관리자 권한
- 현재 모든 계정이 `role=USER`, JWT 인증 시 권한도 `ROLE_USER` 고정.
- 변경
  - 운영진 계정 `users.role`을 `ADMIN`으로 변경 (운영 DB, 2개 계정)
  - 로그인 시 JWT에 `role` 클레임 추가 → `JwtAuthentication`이 `ROLE_ADMIN` 부여
  - `SecurityConfig` : `/api/v1/admin/**` 는 `hasRole("ADMIN")`

### 3-3. 관리자 API (`/api/v1/admin/applications`)

| Method | Path | 설명 |
|---|---|---|
| GET | `?status=PENDING&page=0` | 지원서 목록 (id, 학기, 제출일, 환산점수, 학점, 어학 종류/점수, 지망교) |
| GET | `/{id}` | 상세 + 인증 사진 임시 URL 2개 (10분 유효) |
| PATCH | `/{id}/status` | `{ "status": "APPROVED" \| "REJECTED" }` |

- 응답에 닉네임·이메일은 포함하지 않음 (승인 판단에 불필요)
- 상태 변경은 로그로 남김 (누가, 언제, 어떤 지원서를)

### 3-4. S3 버킷 정책
- 기존 공개 읽기 정책 유지 + `private/*` 에 대해 **우리 계정 외 접근 거부(Deny)** 추가
  ```json
  {
    "Sid": "DenyPrivateOutsideAccount",
    "Effect": "Deny",
    "Principal": "*",
    "Action": "s3:GetObject",
    "Resource": "arn:aws:s3:::globeot-images/private/*",
    "Condition": { "StringNotEquals": { "aws:PrincipalAccount": "<ACCOUNT_ID>" } }
  }
  ```
  - 서버(EC2 역할)의 presign URL은 우리 계정 서명이므로 정상 열람됨

### 3-5. 기존 사진 이전 (운영 데이터 변경 — 별도 승인 후 실행)
- 기존 154장을 `private/applications/` 로 복사 → DB URL 갱신 → 원본 삭제
- 실행 전 `applications` 테이블 백업, 복사 성공 확인 후 원본 삭제

## 4. 프론트 변경안 (프론트팀)

- `/admin/applications` (ADMIN만 접근, 아니면 홈으로)
  - 탭: 대기 / 승인 / 반려
  - 목록 → 클릭 시 상세: 점수 정보 + 사진 2장 + **승인 / 반려** 버튼
- 헤더 메뉴에 ADMIN일 때만 "관리자" 노출

## 5. 배포 순서

1. 백엔드 PR (3-1 ~ 3-3) 머지 → 배포
2. 운영진 계정 role=ADMIN 변경
3. 프론트 관리자 페이지 배포
4. 버킷 정책에 Deny 추가 (3-4)
5. 기존 사진 이전 (3-5)

> 4·5는 관리자 페이지가 동작하는 것을 확인한 뒤 진행 (운영진이 사진을 못 보는 공백 방지)

## 6. 논의할 점

- [ ] 승인 후 인증 사진을 삭제할지 (개인정보 최소 보관) — 삭제 시 되돌릴 수 없음
- [ ] 반려 사유 입력 필요 여부 (사용자에게 노출할지)
- [ ] 관리자 페이지에서 지원서 수정(점수 오입력 정정)까지 할지
