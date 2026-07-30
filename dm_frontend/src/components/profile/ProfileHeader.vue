<!--
  ProfileHeader = 프로필 화면 상단 (Figma 231:1162)
  아바타 + 이름 + 요약, 오른쪽에 "이전 기록 비교하기" / "공유" 버튼.

  시안 값을 ÷1.3672 해서 옮겼다. (아바타 112.109 → 82 등)
-->
<script setup>
import avatarDefault from '@/assets/icons/avatar-default.svg'
import iconShare from '@/assets/icons/share.svg'

defineProps({
  // 완성도 등 상단 작은 문구
  label: { type: String, required: true },
  name: { type: String, required: true },
  // 대화 수 · 업데이트 날짜
  meta: { type: String, required: true },
})
</script>

<template>
  <header class="header">
    <div class="left">
      <img :src="avatarDefault" alt="" class="avatar" />
      <div class="info">
        <p class="label">{{ label }}</p>
        <p class="name">{{ name }}</p>
        <p class="meta">{{ meta }}</p>
      </div>
    </div>

    <!-- 5-1-b. 이전 기록 비교 화면으로 -->
    <RouterLink to="/history" class="chip compare">
      <!--
        시안에서 이 아이콘은 내보낸 에셋이 아니라 막대 3개(div)로 조립돼 있어
        같은 좌표·색으로 그대로 옮겼다. (24px 박스 기준)
      -->
      <span class="stat" aria-hidden="true">
        <i style="left: 2px; top: 9px; height: 11px" />
        <i style="left: 10px; top: 13px; height: 7px" />
        <i style="left: 18px; top: 7px; height: 13px" />
      </span>
      이전 기록 비교하기
    </RouterLink>

    <!-- 9. 내 프로필 공유 설정 화면으로 -->
    <RouterLink to="/share" class="chip">
      <img :src="iconShare" alt="" class="share-icon" />
      공유
    </RouterLink>
  </header>
</template>

<style scoped>
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  height: 100px;
  padding: 20px 24px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  background: var(--dm-white-70);
}

.left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 16px;
}

.avatar {
  display: block;
  flex-shrink: 0;
  width: 82px;
  height: 82px;
}

.info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.label {
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.name {
  font-size: 24px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.meta {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.chip {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 8px;
  background: var(--dm-surface-white-60);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
  cursor: pointer;
  transition: background 0.2s;
}
.chip:hover {
  background: var(--dm-white-90);
}
.chip.compare {
  height: 30px;
}

/* 막대 3개로 만든 통계 아이콘 */
.stat {
  position: relative;
  display: block;
  flex-shrink: 0;
  width: 24px;
  height: 24px;
}
.stat i {
  position: absolute;
  width: 4px;
  border-radius: 1px;
  background: var(--dm-brand-purple);
}

.share-icon {
  display: block;
  flex-shrink: 0;
  width: 14px;
  height: 14px;
}

@media (max-width: 720px) {
  .header {
    height: auto;
    flex-wrap: wrap;
  }
}
</style>
