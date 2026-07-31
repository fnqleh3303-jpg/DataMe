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

  관계별로 보기
    친구는 관계마다 다른 프로필을 공개한다. 왼쪽 프로필의 관계 버튼을 누르면
    · 왼쪽: AI 한마디 · 대표 성향 · 축 점수 · 대화 속 역할이 그 관계 값으로 바뀌고
    · 오른쪽: 그 관계로 공개한 대화만 남는다 (종합은 전부)
    · 궁합(8-7)도 지금 보고 있는 관계의 점수로 계산된다
  데이터는 base(종합)에 관계별 덮어쓰기를 얹는 방식이다 — 관계마다 무엇이
  달라지는지가 한눈에 보이고 중복도 없다.

  ⚠️ 두 시안 모두 안쪽 노드 트리는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료는 이것뿐이다.
       · 8-2: 프레임 1200×1000, Column 560×879 (가운데 x=320)
              글 "유머로 마음을 여는 공감형"(흰 글자), "✦ AI 한마디", "● 대표 성향",
                 "◎ 대화 속 역할", "● 4개 공개 중", "공개 대화 보기",
                 "실제 인물이 아닌 대화 데이터를 기반으로 만든 AI 프로필입니다."
              색 AI Card #111111(어두운 카드) / Traits·Spectrum #f6f6f6 /
                 Track #dddddd + Bar #111111(90%) / Chip #f3f3f3 / Seg·SegTab #f2f2f2 /
                 배지 친구 #eef7f0·#39724a, 연인 #fde9f0·#9d3b63
       · 8-3: 프레임 1200×1000, Modal 640×579 (가운데 x=280)  — 나머지는 PublicConvoList 주석
     섹션 순서와 간격은 내 구성이다. 한도가 풀리면 107:1616 · 107:2331 을 열어 맞춰야 한다.

  ⚠️ 값은 모두 더미다. 백엔드가 붙으면 friends 객체만 API 응답으로 바꾸면 된다.
-->
<script setup>
import { computed, ref, watch } from 'vue'
import FriendProfileCard from '@/components/friend/FriendProfileCard.vue'
import { useRoute, useRouter } from 'vue-router'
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
    // 내가 이 친구를 어떤 관계로 등록했는지 (이름 옆 배지 · 8-5 관계 설정의 기본값)
    relation: '친구',
    completion: 76,
    messages: '4,210',
    // 종합 프로필 — 관계 보기는 여기에 필요한 것만 덮어쓴다
    base: {
      headline: '유머로 마음을 여는 공감형',
      traitNote: '가볍게 분위기를 풀고 마지막에는 진심으로 공감해요.',
      traits: ['유머러스', '잘 웃어줌', '먼저 안부를 물음'],
      axes: [
        { label: '공감 반응', score: 84 },
        { label: '표현 풍부도', score: 72 },
        { label: '답장 속도', score: 61 },
      ],
      role: '대화의 분위기를 띄우는 사람',
      roleNote: '무거워진 대화를 농담으로 한 번 풀고, 마무리는 진지하게 맞춰줘요.',
      matchNote: '공감의 결은 비슷하고, 민주가 대화에 유머를 더해줘요.',
    },
    views: [
      { key: 'all', label: '종합' },
      {
        key: 'friend',
        label: '친구',
        headline: '농담으로 먼저 다가가는 사람',
        traitNote: '친구에게는 장난이 먼저 나오고, 진지한 말은 뒤에 붙여요.',
        traits: ['장난', '빠른 답장', '맞장구'],
        axes: [
          { label: '공감 반응', score: 88 },
          { label: '표현 풍부도', score: 80 },
          { label: '답장 속도', score: 72 },
        ],
        role: '먼저 말 붙이는 사람',
        roleNote: '조용해지면 아무 말이나 던져서 대화를 다시 굴려요.',
        matchNote: '친구 사이에서는 서로 편하게 말이 오가요.',
      },
      {
        key: 'coworker',
        label: '동료',
        headline: '용건부터 챙기는 사람',
        traitNote: '일 이야기에서는 농담을 줄이고 결론부터 말해요.',
        traits: ['간결함', '확인 잘함'],
        axes: [
          { label: '공감 반응', score: 70 },
          { label: '표현 풍부도', score: 52 },
          { label: '답장 속도', score: 78 },
        ],
        role: '진행을 챙기는 사람',
        roleNote: '빠뜨린 게 없는지 마지막에 한 번 더 물어봐요.',
        matchNote: '업무 대화에서는 속도가 잘 맞아요.',
      },
    ],
    // view = 어느 관계로 공개한 대화인지
    convos: [
      {
        id: 1,
        view: 'friend',
        icon: '💬',
        tone: 'mint',
        kind: '감정',
        likes: 24,
        dislikes: 3,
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
        view: 'friend',
        icon: '📊',
        tone: 'blue',
        kind: '관계',
        likes: 41,
        dislikes: 2,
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
        view: 'coworker',
        icon: '👀',
        tone: 'violet',
        kind: '습관',
        likes: 12,
        dislikes: 0,
        title: '선택지를 던지는 방식',
        time: '1시간 전',
        desc: '여러 선택지를 가볍게 던지고 상대의 반응을 살피는 민주 특유의 대화 방식이 드러나요.',
        tags: ['말습관', '선택지 제시'],
        messages: [
          {
            me: false,
            text: '이번 일정 두 갈래로 잡아봤어. 어느 쪽이 편해?',
            at: '19:41',
          },
          { me: true, text: '두 번째가 나을 것 같아요.', at: '19:44' },
          { me: false, text: 'ㅇㅋ 그럼 그걸로. 중간에 막히면 바로 말해줘.', at: '19:45' },
        ],
      },
      {
        id: 4,
        view: 'friend',
        icon: '💬',
        tone: 'warm',
        kind: '감정',
        likes: 36,
        dislikes: 5,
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
    base: {
      headline: '답장은 진심인 고양이형',
      traitNote: '신중하게 말을 꺼내지만, 마음을 열면 누구보다 솔직해요.',
      traits: ['신중함', '솔직함', '오래 들어줌'],
      axes: [
        { label: '공감 반응', score: 77 },
        { label: '표현 풍부도', score: 48 },
        { label: '답장 속도', score: 35 },
      ],
      role: '조용히 곁을 지키는 사람',
      roleNote: '말수는 적지만 중요한 순간에는 가장 먼저 답장해요.',
      matchNote: '공감하는 방식은 닮았지만, 답장 속도는 꽤 달라요.',
    },
    views: [
      { key: 'all', label: '종합' },
      {
        key: 'friend',
        label: '친구',
        headline: '천천히 마음을 여는 사람',
        traitNote: '친구에게는 시간이 걸려도 결국 다 털어놓는 편이에요.',
        traits: ['솔직함', '오래 들어줌'],
        axes: [
          { label: '공감 반응', score: 82 },
          { label: '표현 풍부도', score: 55 },
          { label: '답장 속도', score: 44 },
        ],
        role: '끝까지 들어주는 사람',
        roleNote: '중간에 끊지 않고 상대 말이 끝날 때까지 기다려요.',
        matchNote: '친구 사이에서는 공감의 결이 특히 잘 맞아요.',
      },
      {
        key: 'family',
        label: '가족',
        headline: '말수는 적지만 챙기는 사람',
        traitNote: '가족에게는 표현이 담백해지고 대신 행동으로 챙겨요.',
        traits: ['담백함', '챙김'],
        axes: [
          { label: '공감 반응', score: 68 },
          { label: '표현 풍부도', score: 38 },
          { label: '답장 속도', score: 28 },
        ],
        role: '뒤에서 챙기는 사람',
        roleNote: '먼저 말은 안 꺼내도 필요한 건 미리 준비해 둬요.',
        matchNote: '가족 대화에서는 서로 속도가 느긋해요.',
      },
    ],
    convos: [
      {
        id: 1,
        view: 'friend',
        icon: '💬',
        tone: 'mint',
        kind: '감정',
        likes: 18,
        dislikes: 1,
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
        view: 'friend',
        icon: '📊',
        tone: 'blue',
        kind: '관계',
        likes: 9,
        dislikes: 4,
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
      {
        id: 3,
        view: 'family',
        icon: '👀',
        tone: 'warm',
        kind: '습관',
        likes: 27,
        dislikes: 2,
        title: '말없이 챙긴 흔적',
        time: '지난주',
        desc: '별말 없이 준비물을 미리 챙겨두고 나중에야 짧게 알려준 대화예요.',
        tags: ['챙김', '담백함'],
        messages: [
          { me: false, text: '그거 미리 챙겨뒀어.', at: '08:12' },
          { me: true, text: '어? 말도 없이 언제 했어.', at: '08:20' },
          { me: false, text: '어차피 필요할 것 같아서.', at: '08:21' },
        ],
      },
    ],
  },
  3: {
    name: '김준형',
    relation: '친구',
    completion: 80,
    messages: '6,540',
    base: {
      headline: '조용한 분위기 메이커',
      traitNote: '앞장서지는 않지만 대화가 끊기지 않게 자연스럽게 이어줘요.',
      traits: ['경청', '차분함', '분위기 조율'],
      // ⚠️ 내 점수(myAxes)와 겹치지 않게 둔다 — 똑같으면 궁합이 100점으로 나온다
      axes: [
        { label: '공감 반응', score: 78 },
        { label: '표현 풍부도', score: 70 },
        { label: '답장 속도', score: 52 },
      ],
      role: '대화를 이어 붙이는 사람',
      roleNote: '상대의 말끝을 받아 다음 이야기로 넘겨주는 역할을 자주 맡아요.',
      matchNote: '세 축이 모두 비슷해서 대화 흐름이 잘 맞아요.',
    },
    views: [
      { key: 'all', label: '종합' },
      {
        key: 'friend',
        label: '친구',
        headline: '말끝을 받아주는 사람',
        traitNote: '친구 사이에서는 흐린 말끝도 알아서 이어 붙여줘요.',
        traits: ['경청', '이어 말하기'],
        axes: [
          { label: '공감 반응', score: 83 },
          { label: '표현 풍부도', score: 74 },
          { label: '답장 속도', score: 58 },
        ],
        role: '대화를 이어 붙이는 사람',
        roleNote: '누가 말을 흐리면 자연스럽게 다음 이야기로 넘겨줘요.',
        matchNote: '친구 대화에서는 흐름이 특히 잘 맞아요.',
      },
      {
        key: 'family',
        label: '가족',
        headline: '먼저 안부를 묻는 사람',
        traitNote: '가족에게는 용건 없이도 먼저 연락하는 편이에요.',
        traits: ['안부', '느긋함'],
        axes: [
          { label: '공감 반응', score: 72 },
          { label: '표현 풍부도', score: 60 },
          { label: '답장 속도', score: 40 },
        ],
        role: '먼저 연락하는 사람',
        roleNote: '오래 조용해지면 별일 없어도 한 번 물어봐요.',
        matchNote: '가족 대화에서는 서로 담백하게 오가요.',
      },
    ],
    convos: [
      {
        id: 1,
        view: 'family',
        icon: '👀',
        tone: 'violet',
        kind: '습관',
        likes: 15,
        dislikes: 0,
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
        view: 'friend',
        icon: '📊',
        tone: 'warm',
        kind: '관계',
        likes: 31,
        dislikes: 6,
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
        view: 'friend',
        icon: '💬',
        tone: 'mint',
        kind: '감정',
        likes: 7,
        dislikes: 1,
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

/*
  좋아요·싫어요를 사람별로 나누는 이름.
  대화 id 가 사람마다 1,2,3 으로 겹쳐서, 이걸 안 붙이면
  민주의 1번 대화에 누른 게 준형의 1번 대화에도 켜진다.
  (friends 객체에는 id 칸이 없어 라우트 값을 쓴다)
*/
const reactionScope = computed(() => `friend-${route.params.id ?? 1}`)

// ── 관계별 보기 ──────────────────────────────
const activeView = ref('all')

// base(종합) 위에 고른 관계의 값만 덮어쓴다
const view = computed(() => {
  const picked = friend.value.views.find((item) => item.key === activeView.value)
  return { ...friend.value.base, ...picked }
})

// 종합은 전부, 관계 보기는 그 관계로 공개한 대화만
const visibleConvos = computed(() =>
  activeView.value === 'all'
    ? friend.value.convos
    : friend.value.convos.filter((convo) => convo.view === activeView.value),
)

/*
  8-4 · 8-5 · 8-7 은 페이지가 아니라 가운데 뜨는 모달이다.
  뒤 배경은 그대로 두고 그 위에 상자만 띄운다.
*/
const picked = ref(null)
const setupOpen = ref(false)
const matchOpen = ref(false)

// 친구가 바뀌면(주소 이동) 보기와 열려 있던 모달을 되돌린다
watch(friend, () => {
  activeView.value = 'all'
  picked.value = null
  setupOpen.value = false
  matchOpen.value = false
})

// 관계를 바꾸면 그 관계에 없는 대화가 열려 있을 수 있으니 상세를 닫는다
watch(activeView, () => {
  picked.value = null
})

// 팔로우 눌림 상태 — ⚠️ 화면 안에서만 바뀐다 (백엔드가 붙으면 실제 요청으로)
const isFollowing = ref(false)

function startChat(payload) {
  // 메시지함의 "보낸 대화" 탭에서 이 친구의 AI 와 대화를 시작한다
  // TODO: 고른 관계(payload.relation)·메모는 대화 시작 API 가 생기면 함께 전달
  void payload
  setupOpen.value = false
  router.push({ path: '/messages', query: { tab: 'sent', friend: friend.value.name } })
}
</script>

<template>
  <div class="page">
    <div class="container">
      <div class="body">
        <!-- ── 왼쪽: 8-2 프로필 박스 (9번 공유 설정 화면과 같은 부품) ── -->
        <FriendProfileCard
          class="profile"
          :name="friend.name"
          :badge="friend.relation"
          :completion="friend.completion"
          :messages="friend.messages"
          :view="view"
          :views="friend.views"
          v-model:active-view="activeView"
        >
          <template #actions>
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
                <path v-else d="M6 2.2 V9.8 M2.2 6 H9.8" stroke="currentColor" stroke-width="1.5" />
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
          </template>

          <template #footer>
            <!-- 누르면 8-7. 궁합 상자가 가운데 뜬다 -->
            <button type="button" class="match-btn" @click="matchOpen = true">
              나와 {{ friend.name }}의 궁합 보기
            </button>
          </template>
        </FriendProfileCard>

        <!-- ── 오른쪽: 8-3 공개 대화 목록 박스 ────── -->
        <PublicConvoList
          class="convo-panel"
          :scope="reactionScope"
          :name="friend.name"
          :convos="visibleConvos"
          :view-label="activeView === 'all' ? '' : view.label"
          @open="picked = $event"
        />
      </div>
    </div>

    <!-- 아래 세 개는 모두 페이지를 옮기지 않고 뒤 배경 위에 가운데 뜬다 -->

    <!-- 8-4. 공개 대화 상세 -->
    <PublicConvoDetail
      :convo="picked"
      :scope="reactionScope"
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

    <!-- 8-7. 친구와의 궁합 — 지금 보고 있는 관계의 점수로 계산된다 -->
    <MatchModal
      :open="matchOpen"
      :name="friend.name"
      :friend-axes="view.axes"
      :my-axes="myAxes"
      :summary="view.matchNote"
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
  (박스 안쪽 모양은 FriendProfileCard · PublicConvoList 가 가지고 있다)
*/
.profile {
  flex: 560 1 0;
  min-width: 0;
}
.convo-panel {
  flex: 640 1 0;
  min-width: 0;
}

/*
  아래 두 묶음은 슬롯으로 넘기는 버튼들이다.
  슬롯 내용은 넘기는 쪽(이 파일) 범위로 컴파일되므로 스타일도 여기 둔다.
*/

/* ── 이름 오른쪽 버튼 두 개 ────────────────── */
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

/* ── 궁합 버튼 ─────────────────────────────── */
.match-btn {
  margin-top: 8px;
  width: 100%;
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

@media (prefers-reduced-motion: reduce) {
  .match-btn,
  .mini {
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
