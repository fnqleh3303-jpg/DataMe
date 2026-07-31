// ────────────────────────────────────────────────────────────
// 내가 공개한 대화
//
// 두 화면이 같이 쓴다.
//   · 9. 내 프로필 공유 설정 (/share) — 상대가 보는 모습 미리보기
//   · 5-1. 내 프로필 (/profile)      — 맨 아래 "공개한 대화" 구획
// 한쪽에만 두면 두 화면의 목록이 어긋나므로 여기로 모았다.
//
// view = 어느 관계로 공개했는지 (관계 탭으로 걸러낼 때 쓴다)
// likes / dislikes = 기본 개수. "내가 누른 것"은 reactions 스토어가 따로 담는다.
//
// ⚠️ 값은 모두 더미다. 백엔드가 붙으면 이 배열만 API 응답으로 바꾸면 된다.
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'

export const usePublicConvoStore = defineStore('publicConvos', () => {
  const convos = ref([
    {
      id: 1,
      view: 'friend',
      icon: '💬',
      tone: 'mint',
      kind: '감정',
      likes: 52,
      dislikes: 4,
      title: '먼저 안부를 물은 대화',
      time: '방금',
      desc: '오래 연락이 없던 사이에 용건 없이 먼저 안부를 물으며 대화를 다시 이었어요.',
      tags: ['안부', '분위기 조율'],
      messages: [
        { me: true, text: '오랜만이다. 요즘 어떻게 지내?', at: '10:12' },
        { me: false, text: '나야 뭐 비슷해. 너는?', at: '10:20' },
        { me: true, text: '나도 비슷해. 그냥 한 번 물어보고 싶었어.', at: '10:21' },
      ],
    },
    {
      id: 2,
      view: 'friend',
      icon: '📊',
      tone: 'blue',
      kind: '관계',
      likes: 38,
      dislikes: 7,
      title: '끝까지 들어준 대화',
      time: '어제',
      desc: '상대가 말을 꺼내기까지 오래 걸렸는데도 중간에 끊지 않고 끝까지 들었어요.',
      tags: ['경청', '기다림'],
      messages: [
        { me: false, text: '이거 말할까 말까 며칠 고민했어.', at: '22:02' },
        { me: true, text: '천천히 말해. 끊지 않고 들을게.', at: '22:03' },
        { me: false, text: '고맙다. 말하니까 좀 가볍네.', at: '22:15' },
      ],
    },
    {
      id: 3,
      view: 'coworker',
      icon: '👀',
      tone: 'violet',
      kind: '습관',
      likes: 21,
      dislikes: 1,
      title: '결론부터 말한 대화',
      time: '2일 전',
      desc: '일 이야기에서는 배경 설명을 줄이고 결론과 다음 할 일을 먼저 정리했어요.',
      tags: ['간결함', '확인'],
      messages: [
        { me: true, text: '결론만 먼저요. 이번 건은 다음 주로 미루는 게 맞습니다.', at: '14:02' },
        { me: false, text: '이유는요?', at: '14:03' },
        {
          me: true,
          text: '검토가 하루 더 필요해서요. 일정은 제가 다시 잡아 공유할게요.',
          at: '14:05',
        },
      ],
    },
    {
      id: 4,
      view: 'family',
      icon: '💬',
      tone: 'warm',
      kind: '감정',
      likes: 45,
      dislikes: 2,
      title: '말없이 챙긴 흔적',
      time: '지난주',
      desc: '별말 없이 필요한 걸 미리 준비해 두고 나중에 짧게 알려준 대화예요.',
      tags: ['챙김', '담백함'],
      messages: [
        { me: true, text: '그거 미리 챙겨뒀어요.', at: '08:12' },
        { me: false, text: '어? 말도 없이 언제 했어.', at: '08:20' },
        { me: true, text: '어차피 필요할 것 같아서요.', at: '08:21' },
      ],
    },
  ])

  return { convos }
})
