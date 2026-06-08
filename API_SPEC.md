# Stockbasket API.

> **Base URL** `https://api.stockbasket.io`  
> **Content-Type** `application/json` (SSE 엔드포인트 제외)  
> **인증** 🔒 표시 엔드포인트는 `Authorization: Bearer {access_token}` 헤더 필수

---

## 목차

1. [공통 사항](#1-공통-사항)
2. [이메일 인증 `/api/auth`](#2-이메일-인증-apiauth)
3. [회원 `/api/users`](#3-회원-apiusers)
4. [계정·알림 설정 `/api/users/me`](#4-계정알림-설정-apiusersme--🔒)
5. [종목 바구니 `/api/stocks`](#5-종목-바구니-apistocks--🔒)
6. [뉴스 피드 `/api/news`](#6-뉴스-피드-apinews--🔒) — 6-5. 오늘 요약(전체), 6-6. 오늘 요약(종목별) 추가
7. [알림 `/api/alerts`](#7-알림-apialerts--🔒)
8. [차트 `/api/chart`](#8-차트-apichart--🔒)
9. [공용 바구니 `/api/shared-baskets`](#9-공용-바구니-apishared-baskets--🔒)
10. [에러 코드 전체 목록](#10-에러-코드-전체-목록)

---

## 1. 공통 사항

### 성공 응답
```json
{
  "success": true,
  "message": "OK",
  "data": { ... }
}
```
`data`가 없는 경우 `null`.

### 실패 응답
```json
{
  "code": "USER_404",
  "message": "사용자를 찾을 수 없습니다.",
  "timestamp": "2026-05-07T09:30:00"
}
```

### 페이지네이션 응답 (`Page<T>`)
뉴스 목록처럼 페이지네이션이 적용된 엔드포인트는 `data` 안이 아래 구조:
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "content": [ ... ],
    "page": {
      "size": 10,
      "number": 0,
      "totalElements": 47,
      "totalPages": 5
    }
  }
}
```
**공통 페이지 쿼리 파라미터**

| 파라미터 | 기본값 | 설명 |
|---|---|---|
| `page` | `0` | 페이지 번호 (0-indexed) |
| `size` | 엔드포인트마다 다름 | 페이지 크기 |
| `sort` | — | 정렬 (예: `publishedAt,desc`) |

### Access Token 구조 (JWT Claims)

| Claim | 타입 | 설명 |
|---|---|---|
| `userId` | `string (UUID)` | 사용자 PK |
| `role` | `string` | `ROLE_USER` \| `ROLE_ADMIN` |
| `iat` | `number` | 발급 시각 (epoch) |
| `exp` | `number` | 만료 시각 (epoch) |

---

## 2. 이메일 인증 (`/api/auth`)

> 인증 불필요 (whitelist)

### 회원가입 이메일 인증 플로우

```
[1] POST /api/auth/email/send      → 이메일로 6자리 코드 발송
[2] POST /api/auth/email/verify    → 코드 검증 → verifiedToken 반환
[3] POST /api/users/register       → verifiedToken을 X-Verified-Token 헤더로 전달
```

---

### 2-1. 인증 코드 발송

```
POST /api/auth/email/send
```

**Request Body**
```json
{ "email": "user@example.com" }
```

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `USER_409` | 409 | 이미 가입된 이메일 |
| `VALID_400` | 400 | 이메일 형식 오류 |

---

### 2-2. 인증 코드 검증

```
POST /api/auth/email/verify
```

코드가 일치하면 **verifiedToken** (JWT 문자열, 유효기간 **10분**)을 반환한다.  
이 토큰은 회원가입 요청 시 `X-Verified-Token` 헤더로 사용한다.  
`Authorization: Bearer ...` 형식이 **아님** — 헤더 이름 그대로 토큰 문자열만 전달.

**Request Body**
```json
{
  "email": "user@example.com",
  "code": "483920"
}
```

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": "eyJhbGciOiJIUzI1NiJ9..."
}
```
`data` = verifiedToken 문자열

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `TOKEN_401` | 401 | 코드 불일치 또는 만료 |

---

## 3. 회원 (`/api/users`)

### 3-1. 회원가입

```
POST /api/users/register
```

이메일 인증(`/api/auth/email/verify`)을 먼저 완료해야 한다.  
인증 완료 시 받은 verifiedToken을 `X-Verified-Token` 헤더로 전달.

**Headers**
```
X-Verified-Token: eyJhbGciOiJIUzI1NiJ9...   ← verifiedToken (Bearer 없이 문자열 그대로)
Content-Type: application/json
```

**Request Body**
```json
{
  "password": "Secure@123",
  "nickname": "홍길동",
  "newsletterAlert": true,
  "volatilityAlert": false
}
```

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `password` | `string` | ✅ | 8~20자, 영문 대소문자·숫자·특수문자(`@$!%*#?&`) |
| `nickname` | `string` | ✅ | 2~20자 |
| `newsletterAlert` | `boolean` | ✅ | 뉴스·호재 알림 수신 동의 |
| `volatilityAlert` | `boolean` | ✅ | 급등락 이메일 알림 수신 동의 |

> **이메일은 verifiedToken에서 추출** — 요청 바디에 포함하지 않는다.

> `newsletterAlert` / `volatilityAlert` 동의 값에 따라 서버가 UserSetting 초기값을 자동 설정한다.

**Response** `201 Created`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `TOKEN_401` | 401 | verifiedToken 누락, 만료(10분 초과), 또는 위변조 |
| `USER_409` | 409 | 이미 가입된 이메일 |
| `VALID_400` | 400 | 비밀번호·닉네임 유효성 실패 |

---

### 3-2. 로그인

```
POST /api/users/login
```

**Request Body**
```json
{
  "email": "user@example.com",
  "password": "Secure@123"
}
```

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9..."
  }
}
```
이후 모든 🔒 엔드포인트에 `Authorization: Bearer {accessToken}` 헤더로 사용한다.

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `USER_401` | 401 | 이메일 또는 비밀번호 불일치 |
| `VALID_400` | 400 | 이메일 형식 오류 또는 필드 누락 |

---

### 3-3. 내 정보 조회 🔒

```
GET /api/users/me
```

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "nickname": "홍길동"
  }
}
```

---

### 3-4. 회원 탈퇴 🔒

```
DELETE /api/users/me
```

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

---

## 4. 계정·알림 설정 (`/api/users/me`) 🔒

### 4-1. 닉네임 변경

```
PATCH /api/users/me/account
```

**Request Body**
```json
{ "nickname": "새닉네임" }
```

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `nickname` | `string` | ✅ | 2~20자 |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `VALID_400` | 400 | 닉네임 유효성 실패 |

---

### 4-2. 비밀번호 변경

```
PATCH /api/users/me/password
```

**Request Body**
```json
{
  "currentPassword": "OldPass@1",
  "newPassword": "NewPass@2"
}
```

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `currentPassword` | `string` | ✅ | 현재 비밀번호 |
| `newPassword` | `string` | ✅ | 새 비밀번호 (비밀번호 규칙 동일) |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `USER_401` | 401 | 현재 비밀번호 불일치 |

---

### 4-3. 알림 설정 변경

```
PATCH /api/users/me/alert-settings
```

**Request Body**
```json
{
  "isGlobalAlertEnabled": true,
  "isVolatilityAlertEnabled": true,
  "volatilityThresholdPercent": 3.0,
  "isBadNewsAlertEnabled": true,
  "isGoodNewsAlertEnabled": false,
  "newsImpactThreshold": 70,
  "isEmailAlertEnabled": true
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `isGlobalAlertEnabled` | `boolean` | 전체 알림 ON/OFF (master switch) |
| `isVolatilityAlertEnabled` | `boolean` | 급등락 가격 알림 ON/OFF |
| `volatilityThresholdPercent` | `number` | 급등락 알림 임계값 (%) — 예: `3.0` → 3% 이상 변동 시 알림 |
| `isBadNewsAlertEnabled` | `boolean` | 악재 뉴스 알림 ON/OFF |
| `isGoodNewsAlertEnabled` | `boolean` | 호재 뉴스 알림 ON/OFF |
| `newsImpactThreshold` | `integer` | 뉴스 영향도 알림 최소 임계값 (0~100) |
| `isEmailAlertEnabled` | `boolean` | 이메일 알림 ON/OFF |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

---

## 5. 종목 바구니 (`/api/stocks`) 🔒

### 5-1. 내 바구니 목록 조회

```
GET /api/stocks/basket
```

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "stockCode": "005930",
      "name": "삼성전자",
      "market": "KOSPI",
      "positiveNewsCount": 5,
      "negativeNewsCount": 2,
      "neutralNewsCount": 3
    }
  ]
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 (예: `005930`) |
| `name` | `string` | 종목명 |
| `market` | `string` | `"KOSPI"` \| `"KOSDAQ"` |
| `positiveNewsCount` | `integer` | 긍정 뉴스 수 |
| `negativeNewsCount` | `integer` | 부정 뉴스 수 |
| `neutralNewsCount` | `integer` | 중립 뉴스 수 |

---

### 5-2. 바구니에 종목 추가

```
POST /api/stocks/basket
```

**Request Body**
```json
{ "stockCode": "005930" }
```

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `STOCK_404` | 404 | 존재하지 않는 종목 코드 |
| `STOCK_409` | 409 | 이미 바구니에 담긴 종목 |
| `STOCK_400` | 400 | 바구니 한도 초과 (최대 20개) |

---

### 5-3. 바구니에서 종목 제거

```
DELETE /api/stocks/basket/{stockCode}
```

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 (예: `005930`) |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `STOCK_404` | 404 | 바구니에 없는 종목 |

---

### 5-4. 종목 상세 조회

```
GET /api/stocks/{stockCode}
```

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "stockCode": "005930",
    "name": "삼성전자",
    "market": "KOSPI",
    "positiveNewsCount": 5,
    "negativeNewsCount": 2,
    "neutralNewsCount": 3
  }
}
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `STOCK_404` | 404 | 존재하지 않는 종목 |

---

### 5-5. 종목 검색

```
GET /api/stocks/search?keyword={keyword}
```

**Query Parameter**
| 파라미터 | 필수 | 설명 |
|---|---|---|
| `keyword` | ✅ | 종목명 또는 종목코드 일부 (대소문자 무시) |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "stockCode": "005930",
      "name": "삼성전자",
      "market": "KOSPI",
      "positiveNewsCount": 0,
      "negativeNewsCount": 0,
      "neutralNewsCount": 0
    }
  ]
}
```

---

## 6. 뉴스 피드 (`/api/news`) 🔒

### 뉴스 응답 공통 필드

> `sentimentType`, `impactScore`, `aiComment`가 `null` 또는 `0`이면 AI 분석이 아직 진행 중인 상태.

### 6-1. 내 뉴스 피드 조회

```
GET /api/news
```

내 바구니 종목의 뉴스를 최신순으로 반환한다.

**Query Parameter**
| 파라미터 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `sentiment` | ❌ | — | 감성 필터: `POSITIVE` \| `NEGATIVE` \| `NEUTRAL` |
| `page` | ❌ | `0` | 페이지 번호 |
| `size` | ❌ | `10` | 페이지 크기 |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "content": [
      {
        "id": 1,
        "stockCode": "005930",
        "stockName": "삼성전자",
        "title": "삼성전자, 3분기 영업이익 시장 예상 상회",
        "publisher": "한국경제",
        "sourceUrl": "https://hankyung.com/article/...",
        "publishedAt": "2026-05-07T09:30:00",
        "sentimentType": "POSITIVE",
        "impactScore": 82,
        "aiComment": "실적 예상 상회로 단기 긍정 시그널"
      }
    ],
    "page": {
      "size": 10,
      "number": 0,
      "totalElements": 47,
      "totalPages": 5
    }
  }
}
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `NEWS_400` | 400 | 잘못된 `sentiment` 값 |

---

### 6-2. 뉴스 상세 조회

```
GET /api/news/{newsId}
```

AI 분석 전체 결과를 포함한 상세 응답.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `newsId` | `long` | 뉴스 ID |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "id": 1,
    "stockCode": "005930",
    "stockName": "삼성전자",
    "title": "삼성전자, 3분기 영업이익 시장 예상 상회",
    "content": "삼성전자가 올해 3분기 영업이익으로...",
    "publisher": "한국경제",
    "sourceUrl": "https://hankyung.com/article/...",
    "publishedAt": "2026-05-07T09:30:00",
    "sentimentType": "POSITIVE",
    "impactScore": 82,
    "marketShockScore": 65,
    "reliabilityScore": 90,
    "shortTermImpact": 78,
    "longTermImpact": 55,
    "aiAnalysis": "삼성전자의 3분기 영업이익이 시장 예상치를 15% 상회...",
    "aiVerdict": "단기 매수 관점 유효. 중장기 불확실성 존재."
  }
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `sentimentType` | `string\|null` | `POSITIVE` \| `NEGATIVE` \| `NEUTRAL` — null이면 분석 중 |
| `impactScore` | `integer` | 종합 영향도 (0~100) — 0이면 분석 중 |
| `marketShockScore` | `integer` | 시장 충격 지수 (0~100) |
| `reliabilityScore` | `integer` | 뉴스 신뢰도 (0~100) |
| `shortTermImpact` | `integer` | 단기 영향 (0~100) |
| `longTermImpact` | `integer` | 장기 영향 (0~100) |
| `aiAnalysis` | `string\|null` | AI 분석 전문 |
| `aiVerdict` | `string\|null` | AI 한 줄 판단 |

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `NEWS_404` | 404 | 존재하지 않는 뉴스 |

---

### 6-3. 긴급 뉴스 조회

```
GET /api/news/urgent
```

내 바구니 종목 중 `impactScore` 80 이상인 고영향 뉴스.

**Query Parameter**
| 파라미터 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `page` | ❌ | `0` | 페이지 번호 |
| `size` | ❌ | `5` | 페이지 크기 |

**Response** `200 OK` — 뉴스 Page 응답 (6-1과 동일한 `content` 구조)

---

### 6-4. 특정 종목 뉴스 조회

```
GET /api/news/stock/{stockCode}
```

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 (예: `005930`) |

**Query Parameter**
| 파라미터 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `from` | ❌ | — | 조회 시작일 (`yyyy-MM-dd`). `to`와 함께 쓸 때만 유효 |
| `to` | ❌ | — | 조회 종료일 (`yyyy-MM-dd`). `from`과 함께 쓸 때만 유효 |
| `page` | ❌ | `0` | 페이지 번호 |
| `size` | ❌ | `10` | 페이지 크기 |

> `from`, `to` 둘 다 없으면 전체 최신순. 둘 다 있으면 해당 기간 뉴스만 반환. 하나만 보내면 무시하고 전체 조회.

**Response** `200 OK` — 뉴스 Page 응답 (6-1과 동일한 `content` 구조)

**예시**
```
GET /api/news/stock/005930?from=2026-05-01&to=2026-05-20&page=0&size=10
```

---

### 6-5. 오늘 뉴스 요약 조회 — 내 바구니 전체 🔒

```
GET /api/news/summary
```

내 바구니 종목 전체의 오늘 뉴스 건수를 요약해 반환한다.

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "total": 10,
    "positive": 5,
    "negative": 4
  }
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `total` | `integer` | 오늘 수집된 전체 뉴스 건수 |
| `positive` | `integer` | 그 중 호재(POSITIVE) 건수 |
| `negative` | `integer` | 그 중 악재(NEGATIVE) 건수 |

> 중립 건수 = `total - positive - negative`

---

### 6-6. 오늘 뉴스 요약 조회 — 종목별 🔒

```
GET /api/news/summary/{stockCode}
```

특정 종목의 오늘 뉴스 건수를 요약해 반환한다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 (예: `005930`) |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "total": 3,
    "positive": 2,
    "negative": 1
  }
}
```

---

## 7. 알림 (`/api/alerts`) 🔒

### 알림 응답 공통 필드

```json
{
  "id": 10,
  "stockName": "삼성전자",
  "alertType": "PRICE_SPIKE",
  "message": "삼성전자 주가가 5.08% 급등했습니다.",
  "priceChangeRate": 5.08,
  "isRead": false,
  "createdAt": "2026-05-07T10:15:00"
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `id` | `long` | 알림 ID |
| `stockName` | `string` | 종목명 |
| `alertType` | `string` | `PRICE_SPIKE` \| `PRICE_DROP` \| `HIGH_IMPACT_NEWS` |
| `message` | `string` | 알림 메시지 |
| `priceChangeRate` | `number\|null` | 가격 변동률 (%) — 뉴스 알림이면 null |
| `isRead` | `boolean` | 읽음 여부 |
| `createdAt` | `string` | ISO-8601 datetime |

---

### 7-1. 전체 알림 목록 조회

```
GET /api/alerts
```

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": [ { ...알림 응답... } ]
}
```

---

### 7-2. 미읽 알림 목록 조회

```
GET /api/alerts/unread
```

**Response** `200 OK` — 알림 배열 (7-1과 동일한 구조)

---

### 7-3. 미읽 알림 개수 조회

```
GET /api/alerts/unread/count
```

네비게이션 배지 갱신용.

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": 3 }
```

---

### 7-4. 단건 읽음 처리

```
PATCH /api/alerts/{alertId}/read
```

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `alertId` | `long` | 알림 ID |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

---

### 7-5. 전체 읽음 처리

```
PATCH /api/alerts/read-all
```

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

---

## 8. 차트 (`/api/chart`) 🔒

### 차트 로딩 전략

차트는 두 단계로 구성된다.

```
[1단계 — 마중물] 화면에 즉시 표시할 최근 데이터 로드
  GET /candles/minutes  →  당일 분봉 전체 (9:00~현재)
  GET /candles/daily    →  최근 20 거래일
  GET /candles/weekly   →  최근 20 주

[2단계 — 히스토리] 사용자가 차트를 왼쪽으로 스크롤할 때 추가 로드
  GET /candles/daily?before={nextCursor}&limit=200   →  그 이전 N일
  GET /candles/weekly?before={nextCursor}&limit=200  →  그 이전 N주
```

**분봉은 페이지네이션 없음** — 당일치만 서버가 유지하고, 실시간 틱(SSE)과 조합해서 현재 분봉을 완성한다.

---

### 캔들 응답 공통 구조

#### 단건 캔들 필드

| 필드 | 타입 | 설명 |
|---|---|---|
| `time` | `string` | 분봉: `"yyyy-MM-dd'T'HH:mm"` / 일봉·주봉: `"yyyy-MM-dd"` |
| `open` | `integer` | 시가 (원) |
| `high` | `integer` | 고가 (원) |
| `low` | `integer` | 저가 (원) |
| `close` | `integer` | 종가 (원) |
| `volume` | `integer` | 거래량 |

#### 페이지네이션 응답 필드 (일봉·주봉)

| 필드 | 타입 | 설명 |
|---|---|---|
| `candles` | `Candle[]` | 캔들 목록 — **오름차순 (오래된 것 → 최신)** |
| `hasMore` | `boolean` | `true`이면 더 오래된 데이터가 존재 |
| `nextCursor` | `string\|null` | 다음 요청 시 `before`에 넣을 값 (반환된 캔들 중 가장 오래된 날짜). `hasMore=false`이면 `null` |

> `nextCursor`는 응답에서 직접 꺼내 쓰면 된다 — 별도 계산 불필요.

---

### 8-1. 실시간 가격 SSE 스트림

```
GET /api/chart/{stockCode}/stream
```

> **Content-Type**: `text/event-stream` (SSE — Server-Sent Events)  
> 연결을 끊으면 구독도 해제된다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 (예: `005930`) |

**동작**
- 해당 종목이 Kiwoom 웹소켓에서 수신 중이 아니면 자동으로 구독 시작
- 접속 시점의 현재가를 `snapshot` 이벤트로 즉시 전송 (현재가 없으면 생략)
- 이후 Kiwoom에서 새 틱이 들어올 때마다 `tick` 이벤트 전송 (초당이 아닌 틱 단위)
- 장 외 시간에 접속하면 `snapshot` 이벤트 이후 `tick` 이벤트가 오지 않음

**이벤트 형식**

접속 직후 현재가 즉시 전송:
```
event: snapshot
data: {"stockCode":"005930","price":72300,"time":"2026-05-07T09:30:00.123Z"}
```

이후 틱마다:
```
event: tick
data: {"stockCode":"005930","price":72350,"time":"2026-05-07T09:30:01.456Z"}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 |
| `price` | `integer` | 현재가 (원) |
| `time` | `string` | ISO-8601 UTC 타임스탬프 |

**분봉 차트에서 SSE 틱 처리 방법**

SSE의 `tick` 이벤트는 분봉 단위가 아닌 **체결 단위**로 온다. 프론트엔드에서 현재 분봉을 직접 업데이트해야 한다.

```javascript
const es = new EventSource('/api/chart/005930/stream', {
  headers: { Authorization: `Bearer ${accessToken}` }
});

es.addEventListener('tick', e => {
  const { price, time } = JSON.parse(e.data);
  const minuteKey = time.slice(0, 16); // "2026-05-07T09:31"

  const lastCandle = chart.getLastCandle();
  if (lastCandle?.time === minuteKey) {
    // 현재 분봉 업데이트
    lastCandle.high  = Math.max(lastCandle.high, price);
    lastCandle.low   = Math.min(lastCandle.low, price);
    lastCandle.close = price;
    chart.updateLastCandle(lastCandle);
  } else {
    // 새 분봉 시작
    chart.addCandle({ time: minuteKey, open: price, high: price, low: price, close: price, volume: 0 });
  }
});
```

---

### 8-2. 분봉 조회 (당일)

```
GET /api/chart/{stockCode}/candles/minutes
```

당일 9:00 이후의 1분봉 전체를 반환한다. SSE 스트림과 함께 사용해 실시간 분봉 차트를 완성한다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": [
    { "time": "2026-05-07T09:00", "open": 72000, "high": 72400, "low": 71900, "close": 72300, "volume": 15230 },
    { "time": "2026-05-07T09:01", "open": 72300, "high": 72500, "low": 72200, "close": 72450, "volume": 8740 }
  ]
}
```

**분봉 차트 초기화 흐름**

```
1. GET /candles/minutes  →  오늘 분봉 렌더링
2. GET /stream (SSE)     →  tick 수신 → 마지막 캔들 실시간 업데이트
```

장 외 시간(09:00 이전 또는 15:30 이후) 또는 종목 등록 직후에는 `data: []`가 반환될 수 있다.

---

### 8-3. 일봉 조회 (cursor 페이지네이션)

```
GET /api/chart/{stockCode}/candles/daily
```

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 |

**Query Parameter**
| 파라미터 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `before` | ❌ | — | 이 날짜보다 **이전** 데이터 조회 (`yyyy-MM-dd`). 생략 시 가장 최신 데이터부터 반환 |
| `limit` | ❌ | `20` | 반환할 캔들 수 (최대 `500`) |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "candles": [
      { "time": "2026-04-18", "open": 71500, "high": 72800, "low": 71200, "close": 72300, "volume": 8234567 },
      { "time": "2026-04-21", "open": 72300, "high": 73100, "low": 72100, "close": 72900, "volume": 7123456 }
    ],
    "hasMore": true,
    "nextCursor": "2026-04-18"
  }
}
```

**사용 예시**

```javascript
// 1. 초기 로드 (화면에 즉시 표시)
const { candles, hasMore, nextCursor } = await fetchDailyCandles('005930');
chart.render(candles);

// 2. 사용자가 차트 왼쪽 끝으로 스크롤 시 추가 로드
async function loadMore(cursor) {
  const res = await fetchDailyCandles('005930', { before: cursor, limit: 200 });
  chart.prepend(res.candles);          // 차트 왼쪽에 붙이기
  if (res.hasMore) nextCursor = res.nextCursor;
  else markHistoryComplete();          // hasMore=false → 더 이상 없음
}
```

> `candles`는 항상 **오름차순(오래된 것 → 최신)** 이므로 차트 라이브러리에 그대로 넣으면 된다.

---

### 8-4. 주봉 조회 (cursor 페이지네이션)

```
GET /api/chart/{stockCode}/candles/weekly
```

일봉과 동일한 cursor 페이지네이션 구조. `time`은 해당 주의 **월요일** 날짜.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `stockCode` | `string` | 종목 코드 |

**Query Parameter**
| 파라미터 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `before` | ❌ | — | 이 날짜보다 이전 데이터 조회 (`yyyy-MM-dd`). 생략 시 최신부터 반환 |
| `limit` | ❌ | `20` | 반환할 캔들 수 (최대 `500`) |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "candles": [
      { "time": "2026-04-14", "open": 71000, "high": 73500, "low": 70800, "close": 72900, "volume": 38452100 },
      { "time": "2026-04-21", "open": 72900, "high": 74200, "low": 72500, "close": 73800, "volume": 41230900 }
    ],
    "hasMore": true,
    "nextCursor": "2026-04-14"
  }
}
```

---

### 8-5. 전체 차트 초기화 흐름 (타임프레임 전환 포함)

```
사용자가 종목 선택
        ↓
병렬 호출:
  GET /candles/minutes       → 분봉 차트 초기 렌더링
  GET /candles/daily         → 일봉 차트 초기 렌더링  (before 없음, limit=20)
  GET /candles/weekly        → 주봉 차트 초기 렌더링  (before 없음, limit=20)
  GET /stream (SSE)          → 실시간 틱 수신 시작
        ↓
렌더링 완료 (빠른 초기 표시)
        ↓
사용자가 차트를 왼쪽으로 드래그
        ↓
GET /candles/daily?before={nextCursor}&limit=200   (일봉 추가 로드)
GET /candles/weekly?before={nextCursor}&limit=200  (주봉 추가 로드)
        ↓
hasMore=false 가 될 때까지 반복 → 전체 히스토리 완성
```

---

## 9. 공용 바구니 (`/api/shared-baskets`) 🔒

공용 바구니는 여러 사용자가 함께 관리하는 종목 바구니다. 부부, 친구, 팀 등 그룹 단위로 관심 종목을 공유할 수 있다.

### 공용 바구니 초대 플로우

```
[1] GET  /api/shared-baskets/users/search?email=  → 초대할 유저 닉네임·이메일 사전 확인
[2] POST /api/shared-baskets/{basketId}/invite     → 해당 유저에게 초대 이메일 발송 (48시간 유효)
[3]      수신자가 이메일에서 토큰 확인 → 앱에서 로그인
[4] POST /api/shared-baskets/invitations/accept?token=  → 토큰 제출 → 바구니 합류
```

---

### 응답 공통 필드

**바구니 요약 (`SharedBasketSummaryResponse`)**
```json
{
  "id": 1,
  "name": "우리 가족 바구니",
  "ownerNickname": "홍길동",
  "isOwner": true,
  "memberCount": 2,
  "stockCount": 5
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `id` | `long` | 바구니 ID |
| `name` | `string` | 바구니 이름 |
| `ownerNickname` | `string` | 소유자 닉네임 |
| `isOwner` | `boolean` | 현재 로그인 유저가 소유자인지 여부 |
| `memberCount` | `integer` | 멤버 수 (소유자 제외) |
| `stockCount` | `integer` | 담긴 종목 수 |

---

### 9-1. 유저 검색 (초대 전 확인)

```
GET /api/shared-baskets/users/search?email={email}
```

초대할 유저가 가입되어 있는지 확인하고 닉네임을 보여주는 용도.  
프론트엔드에서 "이 유저에게 초대장을 보내시겠습니까?" 확인 UI에 사용한다.

**Query Parameter**
| 파라미터 | 필수 | 설명 |
|---|---|---|
| `email` | ✅ | 검색할 정확한 이메일 주소 |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "email": "friend@example.com",
    "nickname": "김철수"
  }
}
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `USER_404` | 404 | 가입되지 않은 이메일 |

---

### 9-2. 공용 바구니 생성

```
POST /api/shared-baskets
```

**Request Body**
```json
{ "name": "우리 가족 바구니" }
```

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `name` | `string` | ✅ | 바구니 이름 (최대 30자) |

**Response** `201 Created`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "id": 1,
    "name": "우리 가족 바구니",
    "ownerNickname": "홍길동",
    "isOwner": true,
    "memberCount": 0,
    "stockCount": 0
  }
}
```

---

### 9-3. 내 공용 바구니 목록 조회

```
GET /api/shared-baskets
```

내가 소유하거나 멤버로 참여 중인 바구니를 모두 반환한다.

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": [
    {
      "id": 1,
      "name": "우리 가족 바구니",
      "ownerNickname": "홍길동",
      "isOwner": true,
      "memberCount": 1,
      "stockCount": 3
    },
    {
      "id": 2,
      "name": "친구들 바구니",
      "ownerNickname": "김철수",
      "isOwner": false,
      "memberCount": 3,
      "stockCount": 7
    }
  ]
}
```

---

### 9-4. 공용 바구니 상세 조회

```
GET /api/shared-baskets/{basketId}
```

멤버 목록과 종목 목록을 함께 반환한다. 바구니에 참여 중인 유저만 조회 가능.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "id": 1,
    "name": "우리 가족 바구니",
    "isOwner": true,
    "owner": {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "email": "owner@example.com",
      "nickname": "홍길동"
    },
    "members": [
      {
        "id": "661f9511-f30c-52e5-b827-557766551111",
        "email": "friend@example.com",
        "nickname": "김철수"
      }
    ],
    "stocks": [
      {
        "stockCode": "005930",
        "name": "삼성전자",
        "market": "KOSPI",
        "positiveNewsCount": 0,
        "negativeNewsCount": 0,
        "neutralNewsCount": 0
      }
    ]
  }
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `isOwner` | `boolean` | 현재 로그인 유저가 소유자인지 여부 (멤버 관리 UI 노출 여부 결정에 사용) |
| `owner` | `object` | 소유자 정보 |
| `members` | `array` | 멤버 목록 (소유자 제외) |
| `stocks` | `array` | 담긴 종목 목록 (뉴스 카운트는 공용 바구니에서 0으로 반환) |

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_404` | 404 | 존재하지 않는 바구니 |
| `SHARED_403` | 403 | 참여하지 않은 바구니 |

---

### 9-5. 공용 바구니 삭제

```
DELETE /api/shared-baskets/{basketId}
```

소유자만 삭제 가능. 삭제 시 발송 대기 중인 초대 기록도 함께 삭제된다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_404` | 404 | 존재하지 않는 바구니 |
| `SHARED_403_OWNER` | 403 | 소유자가 아님 |

---

### 9-6. 유저 초대 (이메일 발송)

```
POST /api/shared-baskets/{basketId}/invite
```

바구니에 참여 중인 모든 멤버(소유자 포함)가 초대할 수 있다.  
초대 이메일에는 **48시간 유효한 토큰**이 포함되어 발송된다.  
수신자가 토큰으로 수락 요청(9-7)을 하면 바구니에 합류된다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |

**Request Body**
```json
{ "email": "friend@example.com" }
```

> 초대 전 9-1로 유저 존재 여부를 미리 확인하는 것을 권장한다.

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_404` | 404 | 존재하지 않는 바구니 |
| `SHARED_403` | 403 | 바구니에 참여 중이지 않음 |
| `USER_404` | 404 | 가입되지 않은 이메일 |
| `SHARED_400_SELF` | 400 | 자기 자신 초대 시도 |
| `SHARED_409_MEMBER` | 409 | 이미 바구니의 멤버 |
| `SHARED_409_INVITE` | 409 | 이미 유효한 초대가 발송된 상태 |

---

### 9-7. 초대 수락

```
GET /api/shared-baskets/invitations/accept?token={token}
```

> 인증 불필요 (whitelist) — 이메일의 **수락하기** 버튼이 이 URL로 직접 연결된다.

이메일의 수락하기 버튼을 클릭하면 바로 이 엔드포인트가 호출되어 바구니 멤버로 등록된다.  
별도 로그인 없이 처리되며, 초대 이메일 수신 주소와 가입된 계정 이메일이 일치하는 유저를 자동으로 찾아 등록한다.

**Query Parameter**
| 파라미터 | 필수 | 설명 |
|---|---|---|
| `token` | ✅ | 이메일 버튼 URL에 포함된 초대 토큰 |

**Response** `200 OK`
```json
{
  "success": true,
  "message": "OK",
  "data": {
    "id": 1,
    "name": "우리 가족 바구니",
    "ownerNickname": "홍길동",
    "isOwner": false,
    "memberCount": 2,
    "stockCount": 3
  }
}
```
수락 성공 후 합류된 바구니의 요약 정보를 반환한다. 프론트엔드에서 해당 바구니 상세 화면으로 바로 이동하는 데 사용할 수 있다.

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_404_INVITE` | 404 | 존재하지 않는 토큰 |
| `SHARED_409_ACCEPTED` | 409 | 이미 수락된 초대 |
| `SHARED_400_EXPIRED` | 400 | 만료된 초대 (48시간 초과) |
| `USER_404` | 404 | 초대된 이메일로 가입된 유저 없음 |

---

### 9-8. 바구니 나가기

```
DELETE /api/shared-baskets/{basketId}/leave
```

멤버가 스스로 바구니를 떠난다. 소유자는 나갈 수 없으며 바구니를 삭제(9-5)해야 한다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_404` | 404 | 존재하지 않는 바구니 |
| `SHARED_400_LEAVE` | 400 | 소유자는 나갈 수 없음 |
| `SHARED_404_MEMBER` | 404 | 참여 중이지 않은 바구니 |

---

### 9-9. 멤버 강제 퇴장

```
DELETE /api/shared-baskets/{basketId}/members/{memberId}
```

소유자 전용. 특정 멤버를 바구니에서 내보낸다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |
| `memberId` | `string (UUID)` | 내보낼 멤버의 유저 ID |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_403_OWNER` | 403 | 소유자가 아님 |
| `SHARED_404_MEMBER` | 404 | 해당 멤버가 바구니에 없음 |

---

### 9-10. 공용 바구니에 종목 추가

```
POST /api/shared-baskets/{basketId}/stocks
```

소유자·멤버 모두 가능. 최대 **30개** 종목까지 담을 수 있다.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |

**Request Body**
```json
{ "stockCode": "005930" }
```

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_403` | 403 | 참여 중이지 않은 바구니 |
| `STOCK_404` | 404 | 존재하지 않는 종목 코드 |
| `STOCK_409` | 409 | 이미 바구니에 담긴 종목 |
| `SHARED_400_LIMIT` | 400 | 종목 한도 초과 (최대 30개) |

---

### 9-11. 공용 바구니에서 종목 제거

```
DELETE /api/shared-baskets/{basketId}/stocks/{stockCode}
```

소유자·멤버 모두 가능.

**Path Parameter**
| 파라미터 | 타입 | 설명 |
|---|---|---|
| `basketId` | `long` | 바구니 ID |
| `stockCode` | `string` | 제거할 종목 코드 |

**Response** `200 OK`
```json
{ "success": true, "message": "OK", "data": null }
```

**Error**
| 코드 | HTTP | 조건 |
|---|---|---|
| `SHARED_403` | 403 | 참여 중이지 않은 바구니 |
| `SHARED_404_STOCK` | 404 | 바구니에 담겨있지 않은 종목 |

---

## 10. 에러 코드 전체 목록

| 코드 | HTTP | 설명 |
|---|---|---|
| `TOKEN_401` | 401 | 유효하지 않거나 만료된 토큰 |
| `EXPIRED_TOKEN` | 401 | 토큰 만료 |
| `INVALID_TOKEN` | 401 | 위변조 또는 형식 오류 토큰 |
| `USER_404` | 404 | 사용자를 찾을 수 없음 |
| `USER_409` | 409 | 이미 사용 중인 이메일 |
| `USER_401` | 401 | 이메일 또는 비밀번호 불일치 |
| `STOCK_404` | 404 | 존재하지 않는 종목 |
| `STOCK_409` | 409 | 이미 바구니에 담긴 종목 |
| `STOCK_400` | 400 | 바구니 한도 초과 (최대 20개) |
| `NEWS_404` | 404 | 존재하지 않는 뉴스 |
| `NEWS_400` | 400 | 잘못된 sentiment 값 |
| `VALID_400` | 400 | 요청 유효성 검증 실패 (상세 내용은 message에 포함) |
| `SERVER_500` | 500 | 서버 내부 오류 |
| `SHARED_404` | 404 | 존재하지 않는 공용 바구니 |
| `SHARED_403` | 403 | 바구니 접근 권한 없음 (참여 중이지 않음) |
| `SHARED_403_OWNER` | 403 | 소유자만 수행 가능한 작업 |
| `SHARED_404_MEMBER` | 404 | 해당 멤버를 바구니에서 찾을 수 없음 |
| `SHARED_400_LEAVE` | 400 | 소유자는 바구니를 나갈 수 없음 |
| `SHARED_409_MEMBER` | 409 | 이미 바구니의 멤버 |
| `SHARED_400_SELF` | 400 | 자기 자신을 초대할 수 없음 |
| `SHARED_409_INVITE` | 409 | 이미 유효한 초대가 발송된 상태 |
| `SHARED_404_INVITE` | 404 | 존재하지 않는 초대 토큰 |
| `SHARED_409_ACCEPTED` | 409 | 이미 수락된 초대 |
| `SHARED_400_EXPIRED` | 400 | 만료된 초대 (48시간 초과) |
| `SHARED_400_LIMIT` | 400 | 공용 바구니 종목 한도 초과 (최대 30개) |
| `SHARED_404_STOCK` | 404 | 공용 바구니에 담겨있지 않은 종목 |

---

## 부록 — 회원가입 전체 플로우

```
1. POST /api/auth/email/send        { email }
   → 이메일로 6자리 코드 발송

2. POST /api/auth/email/verify      { email, code }
   → 성공 시 verifiedToken (JWT, 10분 유효) 반환

3. POST /api/users/register
   Header: X-Verified-Token: {verifiedToken}
   Body:   { password, nickname, newsletterAlert, volatilityAlert }
   → 201 Created
```

---

*최종 수정: 2026-06-02*
