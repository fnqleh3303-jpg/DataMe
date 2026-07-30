<!--
  FriendProfileView = 내 친구 공개 프로필 ('/friends/:id')
  Figma: 8-2. 내 친구 공개 프로필 (Relationship Prism) — 원본(흑백) 107:1616
         8-3. 친구 공개 대화 목록 (Relationship Prism) — 원본(흑백) 107:2331

  두 시안을 한 화면에 나란히 놓는다.
    왼쪽  = 8-2 의 프로필 박스
    오른쪽 = 8-3 의 공개 대화 목록 박스 (시안에서는 Modal 이었다)

  폭 비율은 시안의 박스 크기를 그대로 쓴다.
    8-2 Column 560 : 8-3 Modal 640  →  flex: 560 / flex: 640
    컨테이너 1024 (5-1 내 프로필 · 4-3 검토 화면과 같은 값), 본문 976, gap 16
    → 왼쪽 약 448 / 오른쪽 약 512

  ⚠️ 두 시안 모두 안쪽 노드 트리는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료는 이것뿐이다.
       · 8-2: 프레임 1200×1000, Column 560×879 (가운데 x=320)
              글 "유머로 마음을 여는 공감형"(흰 글자), "✦ AI 한마디", "● 대표 성향",
                 "◎ 대화 속 역할", "● 4개 공개 중", "공개 대화 보기",
                 "실제 인물이 아닌 대화 데이터를 기반으로 만든 AI 프로필입니다."
              색 AI Card #111111(어두운 카드) / Traits·Spectrum #f6f6f6 /
                 Track #dddddd + Bar #111111(90%) / Chip #f3f3f3 /
                 배지 친구 #eef7f0·#39724a, 연인 #fde9f0·#9d3b63
       · 8-3: 프레임 1200×1000, Modal 640×579 (가운데 x=280)  — 나머지는 PublicConvoList 주석
     섹션 순서와 간격은 내 구성이다. 한도가 풀리면 107:1616 · 107:2331 을 열어 맞춰야 한다.

  ⚠️ 값은 모두 더미다. 백엔드가 붙으면 friends 객체만 API 응답으로 바꾸면 된다.
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import avatarDefault from '@/assets/icons/avatar-default.svg'
import RelationBadge from '@/components/friend/RelationBadge.vue'
import PublicConvoList from '@/components/friend/PublicConvoList.vue'
import PublicConvoDetail from '@/components/friend/PublicConvoDetail.vue'
import RelationSetupModal from '@/components/friend/RelationSetupModal.vue'
import MatchModal from '@/components/friend/MatchModal.vue'

const route = useRoute()
const router = useRouter()

/*
  ⚠️ 내 축 점수 (더미) — 5-1 내 프로필의 지표에서 같은 이름 세 개를 가져왔다.
     궁합은 이 값과 친구 값의 차이로 계산한다.
*/
const myAxes = [
  { label: '공감 반응', score: 81 },
  { label: '표현 풍부도', score: 75 },
  { label: '답장 속도', score: 43 },
]

const friends = {
  1: {
    name: '김민주',
    relation: '친구',
    completion: 76,
    messages: '4,210',
    headline: '유머로 마음을 여는 공감형',
    traits: ['유머러스', '잘 웃어줌', '먼저 안부를 물음'],
    traitNote: '가볍게 분위기를 풀고 마지막에는 진심으로 공감해요.',
    axes: [
      { label: '공감 반응', score: 84 },
      { label: '표현 풍부도', score: 72 },
      { label: '답장 속도', score: 61 },
    ],
    role: '대화의 분위기를 띄우는 사람',
    roleNote: '무거워진 대화를 농담으로 한 번 풀고, 마무리는 진지하게 맞춰줘요.',
    // 8-7 궁합 한 줄 — 시안에 적혀 있던 문구 그대로
    matchNote: '공감의 결은 비슷하고, 민주가 대화에 유머를 더해줘요.',
    convos: [
      {
        id: 1,
        icon: '💬',
        tone: 'mint',
        kind: '감정',
        title: '감정을 먼저 인정해준 대화',
        time: '방금',
        desc: '일이 뜻대로 풀리지 않을 때 민주가 감정을 먼저 인정해 주고, 작은 선택부터 해보자고 제안한 대화예요.',
        tags: ['감정 인정', '작은 실행', '위로'],
        messages: [
          { me: true, text: '오늘 준비한 거 다 어긋났어. 진짜 힘 빠진다.', at: '21:04' },
          { me: false, text: '아 그거 진심 속상하겠다. 준비 오래 했는데.', at: '21:05' },
          {
            me: false,
            text: '지금은 그냥 속상한 게 당연한 거야. 억지로 괜찮다고 안 해도 돼.',
            at: '21:05',
          },
          { me: true, text: '그렇게 말해주니까 좀 낫다.', at: '21:07' },
          { me: false, text: '내일은 딱 하나만 해보자. 제일 작은 거 하나.', at: '21:08' },
        ],
      },
      {
        id: 2,
        icon: '📊',
        tone: 'blue',
        kind: '관계',
        title: '나를 중심으로 말하기',
        time: '10분 전',
        desc: '상대방을 탓하지 않고 내가 느낀 감정을 중심으로 말하는 방법을 함께 정리했어요.',
        tags: ['대화법', '갈등 완화'],
        messages: [
          { me: true, text: '“너 때문에”라고 말하면 꼭 싸움이 돼.', at: '13:20' },
          {
            me: false,
            text: '그럼 주어를 나로 바꿔보자. “나는 그때 서운했어” 이렇게.',
            at: '13:22',
          },
          { me: true, text: '그건 좀 덜 공격적으로 들리네.', at: '13:23' },
          { me: false, text: '맞아. 사실은 그대로 말하고, 느낌만 내 쪽에 두는 거야.', at: '13:24' },
        ],
      },
      {
        id: 3,
        icon: '👀',
        tone: 'violet',
        kind: '습관',
        title: '선택지를 던지는 방식',
        time: '1시간 전',
        desc: '여러 선택지를 가볍게 던지고 상대의 반응을 살피는 민주 특유의 대화 방식이 드러나요.',
        tags: ['말습관', '선택지 제시'],
        messages: [
          {
            me: false,
            text: '주말에 전시 갈래? 아니면 그냥 산책? 집에서 영화도 괜찮고.',
            at: '19:41',
          },
          { me: true, text: '음… 산책이 제일 좋을 것 같아.', at: '19:44' },
          { me: false, text: 'ㅇㅋ 그럼 산책으로. 안 끌리면 중간에 바꿔도 돼.', at: '19:45' },
        ],
      },
      {
        id: 4,
        icon: '💬',
        tone: 'warm',
        kind: '감정',
        title: '오래 참았던 이야기',
        time: '어제',
        desc: '서로 미뤄두었던 이야기를 꺼내면서도 끝까지 말을 끊지 않고 들어준 기록이에요.',
        tags: ['솔직함', '경청'],
        messages: [
          { me: true, text: '사실 그때 말 못 한 게 하나 있어.', at: '23:10' },
          { me: false, text: '천천히 말해. 끊지 않고 들을게.', at: '23:11' },
          { me: true, text: '고맙다. 생각보다 별거 아닌데 계속 걸렸어.', at: '23:18' },
        ],
      },
    ],
  },
  2: {
    name: '김민서',
    relation: '친구',
    completion: 54,
    messages: '2,980',
    headline: '답장은 진심인 고양이형',
    traits: ['신중함', '솔직함', '오래 들어줌'],
    traitNote: '신중하게 말을 꺼내지만, 마음을 열면 누구보다 솔직해요.',
    axes: [
      { label: '공감 반응', score: 77 },
      { label: '표현 풍부도', score: 48 },
      { label: '답장 속도', score: 35 },
    ],
    role: '조용히 곁을 지키는 사람',
    roleNote: '말수는 적지만 중요한 순간에는 가장 먼저 답장해요.',
    matchNote: '공감하는 방식은 닮았지만, 답장 속도는 꽤 달라요.',
    convos: [
      {
        id: 1,
        icon: '💬',
        tone: 'mint',
        kind: '감정',
        title: '오래 걸린 고백',
        time: '3시간 전',
        desc: '고민을 꺼내기까지 오래 걸렸지만, 한 번 말한 뒤에는 끝까지 솔직하게 이어간 대화예요.',
        tags: ['솔직함', '신중함'],
        messages: [
          { me: false, text: '이거 말할까 말까 며칠 고민했어.', at: '15:02' },
          { me: true, text: '고민한 만큼 중요한 얘기겠네. 편하게 말해줘.', at: '15:03' },
          { me: false, text: '응. 한 번 말하니까 오히려 다 털어놓게 되네.', at: '15:11' },
        ],
      },
      {
        id: 2,
        icon: '📊',
        tone: 'blue',
        kind: '관계',
        title: '다른 의견 맞추기',
        time: '어제',
        desc: '서로 다른 의견을 조심스럽게 확인하면서 접점을 찾아간 기록이에요.',
        tags: ['의견 조율'],
        messages: [
          { me: true, text: '나는 좀 다르게 생각하는데, 들어봐 줄래?', at: '20:31' },
          { me: false, text: '응, 어디가 다른지 먼저 말해줘.', at: '20:32' },
          { me: true, text: '결론은 같은데 순서가 달라. 그거만 맞추면 될 것 같아.', at: '20:35' },
        ],
      },
    ],
  },
  3: {
    name: '김준형',
    relation: '친구',
    completion: 80,
    messages: '6,540',
    headline: '조용한 분위기 메이커',
    traits: ['경청', '차분함', '분위기 조율'],
    traitNote: '앞장서지는 않지만 대화가 끊기지 않게 자연스럽게 이어줘요.',
    // ⚠️ 내 점수(myAxes)와 겹치지 않게 둔다 — 똑같으면 궁합이 100점으로 나온다
    axes: [
      { label: '공감 반응', score: 78 },
      { label: '표현 풍부도', score: 70 },
      { label: '답장 속도', score: 52 },
    ],
    role: '대화를 이어 붙이는 사람',
    roleNote: '상대의 말끝을 받아 다음 이야기로 넘겨주는 역할을 자주 맡아요.',
    matchNote: '세 축이 모두 비슷해서 대화 흐름이 잘 맞아요.',
    convos: [
      {
        id: 1,
        icon: '👀',
        tone: 'violet',
        kind: '습관',
        title: '먼저 건넨 안부',
        time: '방금',
        desc: '오래 말이 없던 사이에 먼저 안부를 물으며 다시 대화를 이은 기록이에요.',
        tags: ['안부', '분위기 조율'],
        messages: [
          { me: false, text: '오랜만이다. 요즘 어떻게 지내?', at: '10:12' },
          { me: true, text: '나야 뭐 비슷해. 너는?', at: '10:20' },
          { me: false, text: '나도 비슷해. 근데 이렇게 물어보고 싶었어.', at: '10:21' },
        ],
      },
      {
        id: 2,
        icon: '📊',
        tone: 'warm',
        kind: '관계',
        title: '서로의 사정 맞추기',
        time: '2일 전',
        desc: '서로의 계획을 맞추면서 상대의 사정을 먼저 확인한 대화예요.',
        tags: ['일정 조율', '배려'],
        messages: [
          { me: true, text: '이번 주는 좀 빡세서 주말밖에 안 될 것 같아.', at: '18:02' },
          { me: false, text: '괜찮아. 너 편한 시간 먼저 말해줘.', at: '18:04' },
          { me: true, text: '토요일 오후면 될 것 같아.', at: '18:05' },
        ],
      },
      {
        id: 3,
        icon: '💬',
        tone: 'mint',
        kind: '감정',
        title: '말끝을 받아준 대화',
        time: '지난주',
        desc: '상대가 흐린 말끝을 자연스럽게 받아 다음 이야기로 넘겨준 흐름이 보여요.',
        tags: ['경청', '이어 말하기'],
        messages: [
          { me: true, text: '그게 좀… 뭐라고 해야 하지.', at: '22:40' },
          { me: false, text: '음, 애매하게 걸리는 느낌이라는 거지?', at: '22:41' },
          { me: true, text: '어 맞아. 딱 그거야.', at: '22:42' },
        ],
      },
    ],
  },
}

// 없는 id 로 들어오면 첫 친구를 보여준다 (백엔드 붙으면 404 처리로 바꾼다)
const friend = computed(() => friends[route.params.id] ?? friends[1])

// 팔로우 눌림 상태 — ⚠️ 화면 안에서만 바뀐다 (백엔드가 붙으면 실제 요청으로)
const isFollowing = ref(false)

/*
  8-5(관계 설정) 과 8-7(궁합) 도 페이지가 아니라 가운데 뜨는 모달이다.
  8-4 와 같은 방식 — 뒤 배경은 그대로 두고 그 위에 상자만 띄운다.
*/
const setupOpen = ref(false)
const matchOpen = ref(false)

function startChat(payload) {
  // 메시지함의 "보낸 대화" 탭에서 이 친구의 AI 와 대화를 시작한다
  // TODO: 고른 관계(payload.relation)·메모는 대화 시작 API 가 생기면 함께 전달
  void payload
  setupOpen.value = false
  router.push({ path: '/messages', query: { tab: 'sent', friend: friend.value.name } })
}

/*
  8-4. 공개 대화 상세는 페이지가 아니라 가운데 뜨는 모달이다. (시안에서도 Modal)
  고른 대화를 여기 담아 두면 모달이 뜨고, null 이 되면 닫힌다.
*/
const picked = ref(null)

// 친구가 바뀌면(주소 이동) 열려 있던 모달을 모두 닫는다
watch(friend, () => {
  picked.value = null
  setupOpen.value = false
  matchOpen.value = false
})
</script>

<template>
  <div class="page">
    <div class="container">
      <div class="body">
        <!-- ── 왼쪽: 8-2 프로필 박스 ─────────────── -->
        <section class="profile">
          <header class="ident">
            <img :src="avatarDefault" alt="" class="avatar" />
            <div class="who">
              <p class="name-row">
                <span class="name">{{ friend.name }}</span>
                <RelationBadge :relation="friend.relation" />

                <span class="name-actions">
                  <!--
                    시안 Add(친구 추가) 자리 — 기능이 팔로우로 바뀌어 문구만 갈았다.
                    색은 시안 그대로 #eef7f0 바탕 + #53a66f 보더 (이 화면의 초록 계열)
                    ⚠️ 누른 상태는 아직 화면 안에서만 바뀐다 (백엔드 없음)
                  -->
                  <button
                    type="button"
                    class="mini add"
                    :class="{ done: isFollowing }"
                    :aria-pressed="isFollowing"
                    @click="isFollowing = !isFollowing"
                  >
                    <svg width="12" height="12" viewBox="0 0 12 12" fill="none" aria-hidden="true">
                      <path
                        v-if="isFollowing"
                        d="M2.5 6.2 L4.9 8.6 L9.5 3.6"
                        stroke="currentColor"
                        stroke-width="1.5"
                      />
                      <path
                        v-else
                        d="M6 2.2 V9.8 M2.2 6 H9.8"
                        stroke="currentColor"
                        stroke-width="1.5"
                      />
                    </svg>
                    {{ isFollowing ? '팔로잉' : '팔로우' }}
                  </button>

                  <!-- 시안 Msg — #111111 어두운 채움 + 흰 글자 → 브랜드 그라데이션 -->
                  <!-- 누르면 8-5. 관계 설정 상자가 가운데 뜬다 -->
                  <button type="button" class="mini msg" @click="setupOpen = true">
                    <!-- 8-1 카드에 있던 것과 같은 종이비행기 (선 2개) -->
                    <svg width="12" height="12" viewBox="0 0 17 17" fill="none" aria-hidden="true">
                      <path
                        d="M1.5 8.5 L15.5 1.5 L8.5 15.5 L7 9.9 Z"
                        stroke="currentColor"
                        stroke-width="1.6"
                        stroke-linejoin="round"
                      />
                      <path d="M7 9.9 L15.5 1.5" stroke="currentColor" stroke-width="1.6" />
                    </svg>
                    메시지 전송
                  </button>
                </span>
              </p>
              <p class="meta">
                프로필 완성도 {{ friend.completion }}% · 분석 대화 {{ friend.messages }}개
              </p>
            </div>
          </header>

          <p class="section-title">✦ AI 한마디</p>
          <!-- 시안에서 유일하게 어두웠던 카드(#111111) → 브랜드 그라데이션 -->
          <div class="comment">
            <p class="headline">{{ friend.headline }}</p>
            <p class="comment-note">{{ friend.traitNote }}</p>
          </div>

          <p class="section-title">● 대표 성향</p>
          <div class="traits">
            <ul class="chips">
              <li v-for="trait in friend.traits" :key="trait" class="chip">{{ trait }}</li>
            </ul>
            <ul class="axes">
              <li v-for="axis in friend.axes" :key="axis.label" class="axis">
                <span class="axis-label">{{ axis.label }}</span>
                <span class="track">
                  <span class="fill" :style="{ width: `${axis.score}%` }" />
                </span>
                <span class="axis-score">{{ axis.score }}</span>
              </li>
            </ul>
          </div>

          <p class="section-title">◎ 대화 속 역할</p>
          <div class="role-box">
            <p class="role">{{ friend.role }}</p>
            <p class="role-note">{{ friend.roleNote }}</p>
          </div>

          <!-- 누르면 8-7. 궁합 상자가 가운데 뜬다 -->
          <button type="button" class="match-btn" @click="matchOpen = true">
            나와 {{ friend.name }}의 궁합 보기
          </button>

          <p class="disclaimer">실제 인물이 아닌 대화 데이터를 기반으로 만든 AI 프로필입니다.</p>
        </section>

        <!-- ── 오른쪽: 8-3 공개 대화 목록 박스 ────── -->
        <PublicConvoList
          class="convo-panel"
          :name="friend.name"
          :convos="friend.convos"
          @open="picked = $event"
        />
      </div>
    </div>

    <!-- 아래 세 개는 모두 페이지를 옮기지 않고 뒤 배경 위에 가운데 뜬다 -->

    <!-- 8-4. 공개 대화 상세 -->
    <PublicConvoDetail
      :convo="picked"
      :name="friend.name"
      :relation="friend.relation"
      @close="picked = null"
    />

    <!-- 8-5. 친구와 대화 (관계 설정) -->
    <RelationSetupModal
      :open="setupOpen"
      :name="friend.name"
      :relation="friend.relation"
      @close="setupOpen = false"
      @start="startChat"
    />

    <!-- 8-7. 친구와의 궁합 -->
    <MatchModal
      :open="matchOpen"
      :name="friend.name"
      :friend-axes="friend.axes"
      :my-axes="myAxes"
      :summary="friend.matchNote"
      @close="matchOpen = false"
    />
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding-bottom: 64px;
}

/* 5-1 내 프로필과 같은 격자 */
.container {
  width: min(1024px, 100% - 48px);
}
.body {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  padding: 24px;
}

/*
  두 박스 폭은 시안 박스 크기를 비율로 쓴다.
  8-2 Column 560 : 8-3 Modal 640 → 본문 976 - gap 16 = 960 을 448 : 512 로 나눈다.
*/
.profile {
  flex: 560 1 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 24px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 16px;
  background: var(--dm-surface-white-65);
}
.convo-panel {
  flex: 640 1 0;
  min-width: 0;
}

/* ── 신분 ─────────────────────────────────── */
.ident {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 8px;
}
.avatar {
  display: block;
  flex-shrink: 0;
  width: 72px;
  height: 72px;
}
.who {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.name-row {
  display: flex;
  align-items: center;
  /* 자리가 좁아지면 버튼이 아래 줄로 내려간다 (이름이 뭉개지지 않게) */
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}

/* ── 이름 오른쪽 버튼 두 개 ────────────────── */
.name-actions {
  margin-left: auto;
  display: flex;
  flex-shrink: 0;
  gap: 6px;
}
.mini {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 10px;
  border: none;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  cursor: pointer;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    filter 0.24s ease,
    background 0.24s ease,
    color 0.24s ease;
}
.mini:hover {
  transform: translateY(-1px);
}
.mini:active {
  transform: scale(0.97);
}

/* 시안 Add — #eef7f0 바탕 + #53a66f 보더 (팔로우 버튼) */
.mini.add {
  box-shadow: inset 0 0 0 1px var(--dm-spring-green-40);
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.mini.add:hover {
  background: var(--dm-spring-green-77-35);
}
/* 이미 팔로우한 상태(= 팔로잉)는 보더를 지워 눌린 느낌만 남긴다 */
.mini.add.done {
  box-shadow: none;
  background: var(--dm-surface-violet-12);
  color: var(--dm-text-muted);
}

/* 시안 Msg — #111111 어두운 채움 + 흰 글자 */
.mini.msg {
  background: var(--dm-gradient-brand);
  color: #fff;
}
.mini.msg:hover {
  filter: brightness(0.95) saturate(1.1);
}
.name {
  font-size: 22px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.meta {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 시안의 섹션 이름은 박스 바깥의 작은 회색 글자였다 */
.section-title {
  margin-top: 8px;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── AI 한마디 ─────────────────────────────── */
.comment {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px;
  border-radius: 12px;
  background: var(--dm-gradient-discovery);
}
.headline {
  font-size: 19px;
  font-weight: 700;
  line-height: 26px;
  color: #fff;
}
.comment-note {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-on-brand-sub);
}

/* ── 대표 성향 ─────────────────────────────── */
.traits,
.role-box {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.chip {
  padding: 6px 12px;
  border-radius: 999px;
  background: var(--dm-surface-violet-16);
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
}

.axes {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.axis {
  display: flex;
  align-items: center;
  gap: 12px;
}
.axis-label {
  flex-shrink: 0;
  width: 76px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.track {
  flex: 1;
  min-width: 0;
  height: 6px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
.fill {
  display: block;
  height: 6px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
.axis-score {
  flex-shrink: 0;
  width: 24px;
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  text-align: right;
}

/* ── 대화 속 역할 ──────────────────────────── */
.role {
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.role-note {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-muted);
}

/* ── 궁합 버튼 · 고지 ──────────────────────── */
.match-btn {
  margin-top: 8px;
  padding: 12px 16px;
  border: none;
  border-radius: 10px;
  background: var(--dm-gradient-brand);
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: #fff;
  cursor: pointer;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    filter 0.24s ease;
}
.match-btn:hover {
  transform: translateY(-1px);
  filter: brightness(0.95) saturate(1.1);
}
.match-btn:active {
  transform: scale(0.98);
}

.disclaimer {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

@media (prefers-reduced-motion: reduce) {
  .match-btn,
  .mini,
  .fill {
    transition: none;
  }
  .match-btn:hover,
  .match-btn:active,
  .mini:hover,
  .mini:active {
    transform: none;
  }
}

/* 좁아지면 두 박스를 위아래로 쌓는다 */
@media (max-width: 1000px) {
  .body {
    flex-direction: column;
  }
  .profile,
  .convo-panel {
    flex: 1 1 auto;
    width: 100%;
  }
}
@media (max-width: 640px) {
  .body {
    padding-inline: 0;
  }
}
</style>
