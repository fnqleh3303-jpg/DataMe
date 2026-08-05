<!--
  ProfileIdentityCard = 내 프로필 맨 위 박스 (Figma 231:1162 + 231:1191)

  예전에는 두 박스였다.
    · ProfileHeader   — 아바타 · 이름 · 완성도 · 이전 기록 비교 / 공유 버튼
    · AiCommentCard   — AI 한마디 (그라데이션 카드)
  요청대로 하나로 합치고 그라데이션을 뺐다.
  겉모습은 같은 화면의 "대화 성향 스펙트럼" 카드와 같게 맞췄다.
    padding 20 / 보더 --dm-border-violet-35 / radius 16 / --dm-surface-white-50

  위아래 두 부분은 연한 선으로만 나눈다 (박스를 또 겹치지 않게).
-->
<script setup>
import avatarDefault from '@/assets/icons/avatar-default.svg'
import iconShare from '@/assets/icons/share.svg'

defineProps({
  // 완성도 등 상단 작은 문구
  label: { type: String, required: true },
  name: { type: String, required: true },
  // 이름 아래에 붙는 닉네임 (GET /users/me 의 nickname)
  nickname: { type: String, default: '' },
  // 프로필 사진 URL (GET /users/me 의 userImageUrl) — 없으면 기본 이미지
  imageUrl: { type: String, default: '' },
  // 대화 수 · 업데이트 날짜 (빈 문자열이면 줄 자체를 그리지 않는다)
  meta: { type: String, default: '' },
  // AI 가 붙여준 유형 이름
  commentTitle: { type: String, required: true },
  // 설명 한 문장
  commentDescription: { type: String, required: true },
  /*
    과거 기록을 보고 있을 때 돌아갈 곳 (예: '/profile?relation=friend').
    값이 있으면 오른쪽 버튼이 "지금 내 프로필 보기" 하나로 바뀐다.
    (과거 기록에서 "이전 기록 비교하기 · 공유"는 할 일이 아니다)
  */
  backToNow: { type: String, default: '' },
})
</script>

<template>
  <section class="card">
    <!-- ── 위: 이름 ─────────────────────────────── -->
    <header class="ident">
      <img :src="imageUrl || avatarDefault" alt="" class="avatar" />

      <div class="info">
        <p class="label">{{ label }}</p>
        <p class="name">{{ name }}</p>
        <!-- @ 는 화면에서만 붙인다 (서버가 주는 nickname 에는 없다) -->
        <p v-if="nickname" class="nickname">@{{ nickname }}</p>
        <p v-if="meta" class="meta">{{ meta }}</p>
      </div>

      <!-- 과거 기록을 볼 때는 "지금으로 돌아가기" 하나만 둔다 -->
      <div v-if="backToNow" class="actions">
        <RouterLink :to="backToNow" class="chip">지금 내 프로필 보기</RouterLink>
      </div>

      <div v-else class="actions">
        <!-- 5-1-b. 이전 기록 비교 화면으로 -->
        <RouterLink to="/history" class="chip">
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
      </div>
    </header>

    <div class="divider" />

    <!-- ── 아래: AI 한마디 ──────────────────────── -->
    <div class="comment">
      <p class="comment-label">✦ AI 한마디</p>
      <div class="comment-row">
        <p class="comment-title">{{ commentTitle }}</p>
        <p class="comment-desc">{{ commentDescription }}</p>
      </div>
    </div>
  </section>
</template>

<style scoped>
/* 같은 화면의 대화 성향 스펙트럼 카드와 같은 값 */
.card {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
}

/* ── 이름 ─────────────────────────────────── */
.ident {
  display: flex;
  align-items: center;
  gap: 16px;
}

.avatar {
  display: block;
  flex-shrink: 0;
  width: 72px;
  height: 72px;
  /* 실제 사진이 들어와도 기본 이미지처럼 원형으로 */
  border-radius: 50%;
  object-fit: cover;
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
/* 이름 바로 아래 — 이름보다 작고 옅게 (@닉네임 형태) */
.nickname {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-body, var(--dm-text-muted));
}

.meta {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}
/*
  ⚠️ 두 버튼의 높이를 40px 로 고정한다.
     안쪽 아이콘 크기가 달라(통계 24px / 공유 14px) 내용에 맡기면
     "이전 기록 비교하기" 40px · "공유" 31.6px 로 어긋났다.
     더 큰 쪽(이전 기록 비교하기)에 맞췄다.
*/
.chip {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  padding: 0 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 8px;
  background: var(--dm-surface-white-60);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
  transition:
    background 0.2s,
    color 0.2s;
}
.chip:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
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

/* 한 박스 안에서 두 부분을 나누는 연한 선 */
.divider {
  height: 1px;
  background: var(--dm-border-violet-35);
}

/* ── AI 한마디 ─────────────────────────────── */
.comment {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.comment-label {
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
/*
  ⚠️ 예전에는 제목 폭이 213px 로 고정돼 있어 "답장은 진심인 고양이형" 이
     두 줄로 쪼개졌고, flex-end 라 설명과 첫 줄도 어긋났다.
     폭을 글자에 맞추고(한 줄 유지) 두 글의 첫 줄 밑선을 맞췄다.
*/
.comment-row {
  display: flex;
  align-items: baseline;
  gap: 20px;
}
.comment-title {
  flex-shrink: 0;
  font-size: 22px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
}
.comment-desc {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  line-height: 22px;
  color: var(--dm-text-muted);
}

@media (max-width: 860px) {
  /* 좁아지면 버튼을 이름 아래로 내린다 */
  .ident {
    flex-wrap: wrap;
  }
  .actions {
    width: 100%;
  }
}
@media (max-width: 720px) {
  /* 좁아지면 위아래로 쌓고, 그때는 제목도 줄바꿈을 허용한다 */
  .comment-row {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .comment-title {
    white-space: normal;
    word-break: keep-all;
  }
}
</style>
