<!--
  FriendCard = 팔로우 목록의 한 줄 (Figma 107:1569 "Friend Card")

  시안 값 그대로 옮겼다 (8-1 은 앱 셸 화면이라 확대 배율이 없다).
    카드 712×120 / padding 20 / radius 16 / 보더 1px
    아바타 80 원형 → gap 16 → Info 524 → 오른쪽 끝 36×36 버튼

  이름과 배지 글자는 시안에서 auto-width 라 폭으로 크기를 맞췄다.
  ("김민주" 47px → 17px / "친구" 21px → 11px. 이 폰트의 한글 자폭은 약 0.92em)

  ⚠️ 시안 오른쪽 끝의 전송 버튼(Send 36×36) 자리에 X 버튼을 뒀다.
     같은 크기·같은 위치라 시안 격자는 그대로다.
     이 버튼이 팔로잉 탭에서는 팔로우 취소, 팔로워 탭에서는 팔로워 삭제다.
     어느 쪽인지는 쓰는 화면이 cancelLabel 로 정한다.

  ⚠️ 카드 전체가 공개 프로필(8-2)로 가는 링크인데, 링크 안에 버튼을 넣으면
     잘못된 HTML 이 된다. 그래서 바깥 상자(li)가 카드 모양과 확대를 맡고,
     그 안에서 링크와 X 버튼이 나란히 놓인다.
-->
<script setup>
import avatarDefault from '@/assets/icons/avatar-default.svg'
import RelationBadge from '@/components/friend/RelationBadge.vue'

defineProps({
  name: { type: String, required: true },
  // 프로필 사진 URL — 없으면 기본 이미지
  imageUrl: { type: String, default: '' },
  // 닉네임 (@juju). 목록 검색이 이 값도 찾으므로 화면에도 보여준다
  handle: { type: String, default: '' },
  // 이름 옆 배지. 비우면 배지가 없다 (시안은 세 장 모두 "친구" 였다)
  badge: { type: String, default: '' },
  // "유쾌한 공감형 · 프로필 완성도 76%" — 없으면 줄을 그리지 않는다
  summary: { type: String, default: '' },
  // X 버튼을 보여줄지 (지울 수 없는 목록에 쓸 때 끈다)
  cancellable: { type: Boolean, default: true },
  // 요청이 나가 있는 동안 — 연타로 두 번 보내지 않게 버튼을 잠근다
  busy: { type: Boolean, default: false },
  // 8-2. 공개 프로필 경로 (예: '/friends/1')
  to: { type: String, required: true },
  // X 버튼 설명 — 목록에 따라 "팔로우 취소" / "팔로워 삭제" 로 달라진다
  cancelLabel: { type: String, default: '팔로우 취소' },
})

defineEmits(['cancel'])
</script>

<template>
  <li class="card">
    <RouterLink :to="to" class="main" :aria-label="`${name} 공개 프로필 보기`">
      <img :src="imageUrl || avatarDefault" alt="" class="avatar" />

      <div class="info">
        <p class="name-row">
          <span class="name">{{ name }}</span>
          <RelationBadge v-if="badge" :relation="badge" />
        </p>
        <!-- 닉네임은 이름 바로 아래에 (내 프로필 화면과 같은 배치) -->
        <p v-if="handle" class="handle">@{{ handle }}</p>
        <p v-if="summary" class="summary">{{ summary }}</p>
      </div>
    </RouterLink>

    <button
      v-if="cancellable"
      type="button"
      class="cancel"
      :aria-label="`${name} ${cancelLabel}`"
      :title="cancelLabel"
      :disabled="busy"
      @click="$emit('cancel')"
    >
      <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <path d="M4 4 L12 12 M12 4 L4 12" stroke="currentColor" stroke-width="1.6" />
      </svg>
    </button>
  </li>
</template>

<style scoped>
/* 카드 모양과 확대는 바깥 상자가 맡는다 (안쪽 링크와 X 버튼이 함께 커지도록) */
.card {
  display: flex;
  align-items: center;
  gap: 16px;
  height: 120px;
  padding: 20px;
  /* Figma 는 보더를 프레임 안쪽에 그린다 → inset box-shadow */
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 16px;
  background: var(--dm-surface-white-65);
  /* 마우스를 올리면 살짝 커지며 떠오른다 (5-3 · 5-1-b 와 같은 값) */
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.card:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}

/* 프로필로 가는 링크 — 아바타부터 요약까지 */
.main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 16px;
}

.avatar {
  display: block;
  flex-shrink: 0;
  width: 80px;
  height: 80px;
  /* 실제 사진이 들어와도 기본 이미지처럼 원형으로 */
  border-radius: 50%;
  object-fit: cover;
}

.info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  /* 이름줄 20 + 4 + 요약 16 = 40 (시안 Info 높이) */
  gap: 4px;
}

.name-row {
  display: flex;
  align-items: center;
  /* 시안: 이름 폭 47 + 8 = 배지 x좌표 55 */
  gap: 8px;
  min-width: 0;
}
.name {
  font-size: 17px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.28s ease;
}
/* 이름보다 작고 연하게 — 헤더 사용자 검색의 @닉네임과 같은 결 */
/* 이름 아래 한 줄 — 이름보다 작고 옅게 (내 프로필 카드와 같은 위계) */
.handle {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.card:hover .name {
  color: var(--dm-brand-purple);
}

.summary {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/*
  시안 Send 가 있던 자리(36×36, 오른쪽 20). 취소하는 버튼이라
  평소에는 연하게 두고 올렸을 때만 붉은 계열로 바뀐다.
*/
.cancel {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  padding: 0;
  border: none;
  border-radius: 12px;
  background: transparent;
  color: var(--dm-text-placeholder);
  cursor: pointer;
  transition:
    background 0.24s ease,
    color 0.24s ease,
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}
.cancel:hover:not(:disabled) {
  transform: scale(1.08);
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}
.cancel:active:not(:disabled) {
  transform: scale(0.96);
}
/* 요청이 나가 있는 동안 */
.cancel:disabled {
  cursor: default;
  opacity: 0.5;
}

@media (prefers-reduced-motion: reduce) {
  .card,
  .name,
  .cancel {
    transition: none;
  }
  /* 움직임을 줄이는 설정이면 크기는 그대로 두고 색만 바뀐다 */
  .card:hover,
  .cancel:hover,
  .cancel:active {
    transform: none;
  }
}

/* 좁은 화면에서는 높이를 풀고 아바타를 줄인다 */
@media (max-width: 640px) {
  .card {
    height: auto;
    gap: 12px;
    padding: 16px;
  }
  .main {
    gap: 12px;
  }
  .avatar {
    width: 56px;
    height: 56px;
  }
}
</style>
