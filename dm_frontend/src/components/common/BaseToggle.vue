<!--
  BaseToggle = 온/오프 스위치 (트랙 44x24)
  Figma 289:1279(알림 드롭다운) / 288:1436(설정) 의 토글.
  켜지면 브랜드 그라데이션, 꺼지면 연보라 트랙.

  사용 예: <BaseToggle v-model="enabled" />
-->
<script setup>
const model = defineModel({ type: Boolean, default: false })

defineProps({
  // true 면 조작할 수 없게 잠근다 (반투명 표시)
  disabled: { type: Boolean, default: false },
})
</script>

<template>
  <label class="toggle" :class="{ disabled }">
    <input v-model="model" type="checkbox" class="native" :disabled="disabled" />
    <span class="track" :class="{ on: model }">
      <span class="knob" />
    </span>
  </label>
</template>

<style scoped>
.toggle {
  display: inline-flex;
  cursor: pointer;
}
.toggle.disabled {
  cursor: not-allowed;
  opacity: 0.45;
}
.native {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
}
.track {
  position: relative;
  width: 44px;
  height: 24px;
  flex-shrink: 0;
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-violet-18);
  transition: background 0.2s;
}
.track.on {
  background: var(--dm-gradient-brand);
}
.knob {
  position: absolute;
  top: 3px;
  left: 3px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.2);
  transition: transform 0.2s;
}
.track.on .knob {
  transform: translateX(20px);
}
.native:focus-visible + .track {
  outline: 2px solid var(--dm-blue-63);
  outline-offset: 2px;
}
</style>
