<!--
  BaseCheckbox = 라벨이 붙은 체크박스
  Figma 206:620 AutoLogin (시안 27px 박스를 데스크톱 밀도에 맞춰 22px 로 축소)

  실제 <input type="checkbox"> 를 숨겨두고 모양만 직접 그린다.
  → 키보드 조작·라벨 클릭 같은 기본 동작을 그대로 쓸 수 있다.

  사용 예: <BaseCheckbox v-model="autoLogin">자동 로그인</BaseCheckbox>
-->
<script setup>
import checkIcon from '@/assets/icons/check.svg'

const model = defineModel({ type: Boolean, default: false })
</script>

<template>
  <label class="checkbox-label">
    <input v-model="model" type="checkbox" class="native" />
    <span class="box" :class="{ checked: model }">
      <!-- Figma 206:622 — 내보낸 SVG 그대로 사용 -->
      <img v-show="model" :src="checkIcon" alt="" class="check" width="14" height="14" />
    </span>
    <span class="text"><slot /></span>
  </label>
</template>

<style scoped>
.checkbox-label {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
}

/* 실제 input 은 화면에서 감추되 접근성은 유지 */
.native {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
}

/* 시안(1.25배)의 27px 를 로그인 화면 축소에 맞춰 한 단계 줄였다 */
.box {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  flex-shrink: 0;
  background: var(--dm-checkbox-bg);
  border: 1.5px solid var(--dm-checkbox-border);
  border-radius: 6px;
}
/*
  체크 아이콘이 흰색(stroke="white")이라 연한 기본 배경에서는 보이지 않는다.
  체크된 상태에서만 배경을 브랜드 퍼플로 채워 흰 체크가 읽히게 함.
*/
.box.checked {
  background: var(--dm-brand-purple);
}
.native:focus-visible + .box {
  outline: 2px solid var(--dm-blue-63);
  outline-offset: 2px;
}

.check {
  display: block;
  width: 14px;
  height: 14px;
}

.text {
  font-size: 15px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
}
</style>
