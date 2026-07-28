# dm_frontend

Vue 3 + Vite 기반 프론트엔드 프로젝트입니다.

---

## 🚀 시작하기

```sh
# 1. 패키지 설치
npm install

# 2. 환경변수 파일 준비 (견본을 복사해서 .env 생성)
cp .env.example .env

# 3. 개발 서버 실행 → http://localhost:5173
npm run dev
```

기타 명령어:

```sh
npm run build     # 배포용 빌드 (dist/ 생성)
npm run preview   # 빌드 결과 미리보기
npm run lint      # 코드 검사 + 자동 수정
npm run format    # 코드 포맷팅
```

**요구 버전:** Node.js `^22.18.0 || >=24.12.0`

---

## 🧰 기술 스택

| 분류 | 사용 |
|---|---|
| 프레임워크 | Vue 3 (Composition API, `<script setup>`) |
| 빌드 도구 | Vite |
| 라우팅 | Vue Router |
| 상태 관리 | Pinia |
| 코드 품질 | ESLint + oxlint + Prettier |

---

## 📁 폴더 구조

```
dm_frontend/
├─ .env                 # 실제 환경변수 값 (git 제외 — 각자 관리)
├─ .env.example         # 필요한 env 목록 견본 (git 포함)
├─ vite.config.js       # Vite 설정 (@ = src 별칭 등)
├─ index.html           # 앱이 올라가는 실제 HTML 껍데기
│
└─ src/
   ├─ main.js           # 앱 시작점 (Vue/Router/Pinia 연결 후 마운트)
   ├─ App.vue           # 최상위 컴포넌트 (레이아웃으로 감싸고 페이지 렌더)
   │
   ├─ api/              # 서버 통신 담당
   │  ├─ client.js      #   ├ 공통 요청 함수 ("전화기" — 서버주소/헤더/에러처리)
   │  └─ example.js     #   └ 도메인별 API 함수 (게시글/유저 등, 도메인별로 늘림)
   │
   ├─ assets/           # 전역 CSS, 이미지, 폰트
   │
   ├─ components/       # 재사용 UI 부품 (페이지 안의 작은 조각)
   │  └─ common/        #   └ 공통 부품 (버튼, 모달, 입력창 등)
   │
   ├─ config/           # 설정값 모음
   │  └─ env.js         #   └ 환경변수를 한 곳에서 정리해서 내보냄
   │
   ├─ layouts/          # 여러 페이지가 공유하는 뼈대 (헤더/푸터)
   │  └─ DefaultLayout.vue
   │
   ├─ router/           # 주소 ↔ 페이지 연결
   │  └─ index.js
   │
   ├─ stores/           # Pinia 전역 상태 ("공용 창고")
   │  └─ counter.js
   │
   └─ views/            # 라우트에 연결되는 "페이지" 단위 컴포넌트
      ├─ HomeView.vue   #   '/'
      └─ AboutView.vue  #   '/about'
```

---

## 🧩 각 폴더 역할 (한눈에)

식당에 비유하면 이해가 빠릅니다. 🍽️

| 폴더 | 비유 | 하는 일 |
|---|---|---|
| `main.js` | 개업 스위치 | 앱을 켜고 도구들을 연결 |
| `App.vue` | 건물 전체 | 최상위 껍데기 |
| `layouts/` | 공통 인테리어 | 어느 페이지든 똑같은 헤더/푸터 |
| `views/` | 페이지 한 장 | URL 하나당 화면 하나 |
| `components/` | 레고 블록 | 여러 곳에서 재사용하는 부품 |
| `router/` | 길 안내판 | 주소와 페이지를 연결 |
| `stores/` | 공용 창고 | 여러 페이지가 함께 보는 데이터 |
| `api/` | 전화기 | 백엔드 서버와 통신 |
| `config/` | 설정값 모음집 | 환경마다 달라지는 값 정리 |

> 💡 헷갈리기 쉬운 구분: **`views` = 페이지(전체 화면)**, **`components` = 부품(페이지 안의 조각)**

---

## 🔗 경로 별칭 `@`

`@` 는 `src/` 를 가리킵니다. 지저분한 상대경로 대신 사용하세요.

```js
// ❌ import BaseButton from '../../components/common/BaseButton.vue'
// ✅
import BaseButton from '@/components/common/BaseButton.vue'
```

(설정은 `vite.config.js` 에 있음)

---

## 🔐 환경변수 (`.env`)

- Vite 에서 **프론트로 노출할 값은 반드시 이름이 `VITE_` 로 시작**해야 합니다.
- 프론트 env 값은 **빌드 시 코드에 박혀 브라우저에 그대로 노출**됩니다.
  → **공개돼도 안전한 값만** 넣으세요. (예: API 서버 주소)
  → DB 비밀번호, 시크릿 키 등 진짜 비밀은 **절대 넣지 말 것** (백엔드 담당).
- 실제 `.env` 는 커밋하지 않고, 목록 견본인 `.env.example` 만 커밋합니다.

현재 사용 중인 값:

| 변수 | 설명 | 예시 |
|---|---|---|
| `VITE_API_BASE_URL` | 백엔드 API 서버 주소 | `http://localhost:8080` |

---

## 🔄 데이터 흐름 (기본 패턴)

```
사용자 → views(페이지) → components(부품)
                ↓
            stores(공용 창고)  ←→  api(서버 통신) → 백엔드
```

부품을 만들어 페이지에 배치하고 → router 로 페이지를 연결하고 →
필요하면 api 로 서버와 통신하고 → 공용 데이터는 store 에 둔다.
이 흐름만 기억하면 나머지는 이 패턴을 반복해 늘려나가면 됩니다.

---

## 🛠️ 권장 개발 환경

- **에디터:** [VS Code](https://code.visualstudio.com/) + [Vue (Official)](https://marketplace.visualstudio.com/items?itemName=Vue.volar) 확장 (Vetur 는 비활성화)
- **브라우저:** [Vue.js devtools](https://chromewebstore.google.com/detail/vuejs-devtools/nhdogjmejiglipccpnnnanhbledajbpd)
