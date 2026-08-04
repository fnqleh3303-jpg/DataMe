<!--
  FormField = "라벨 + 입력창 + 안내문" 한 세트

  size:
    'md' — 회원가입 화면 기준 (Figma 206:754 등)
    'lg' — 로그인 화면 기준 (Figma 206:609). md 값의 정확히 1.25배다.

  입력창 오른쪽에 버튼이 필요하면 #suffix 슬롯을 쓴다. (예: 이메일 인증하기)

  사용 예:
    <FormField v-model="form.name" label="이름" placeholder="실명을 입력하세요" />
    <FormField v-model="form.userId" size="lg" label="아이디" placeholder="아이디를 입력하세요" />
-->
<script setup>
// v-model 로 값을 주고받는다
const model = defineModel({ type: String, default: '' })

defineProps({
  label: { type: String, required: true },
  // 라벨 옆 회색 부가문구 (예: '(선택)')
  optionalText: { type: String, default: '' },
  placeholder: { type: String, default: '' },
  // 입력창 아래 안내문
  helper: { type: String, default: '' },
  /*
    true 면 안내문과 테두리가 붉어진다.
    (규칙을 어겼을 때 — 비밀번호 형식 · 닉네임 중복 등)
  */
  error: { type: Boolean, default: false },
  type: { type: String, default: 'text' },
  size: { type: String, default: 'md' }, // 'md' | 'lg'
})
</script>

<template>
  <div class="field" :class="size">
    <div class="label-row">
      <span class="label">{{ label }}</span>
      <span v-if="optionalText" class="optional">{{ optionalText }}</span>
    </div>

    <div class="input-box" :class="{ error }">
      <input
        v-model="model"
        class="input"
        :type="type"
        :placeholder="placeholder"
        :aria-invalid="error || undefined"
      />
      <!-- 입력창 안 오른쪽에 들어가는 버튼 자리 -->
      <slot name="suffix" />
    </div>

    <p v-if="helper" class="helper" :class="{ error }">{{ helper }}</p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: 9.6px;
  width: 100%;
}

.label-row {
  display: flex;
  align-items: center;
  gap: 7.2px;
}
.label {
  font-size: 15.6px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
}
.optional {
  font-size: 14.4px;
  font-weight: 400;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}

.input-box {
  display: flex;
  align-items: center;
  gap: 9.6px;
  height: 48px;
  padding: 16.8px 19.2px;
  background: var(--dm-surface-white-55);
  border: 1.2px solid var(--dm-border-violet-45);
  border-radius: var(--dm-radius-lg);
}
.input-box:focus-within {
  border-color: var(--dm-blue-63);
}
/* 규칙을 어겼을 때 — 포커스 중에도 붉은 테두리를 유지한다 */
.input-box.error,
.input-box.error:focus-within {
  border-color: var(--dm-brand-coral);
}

.input {
  flex: 1 0 0;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 16.8px;
  color: var(--dm-text-heading);
}
.input::placeholder {
  color: var(--dm-text-placeholder);
}

.helper {
  font-size: 14.4px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.helper.error {
  color: var(--dm-red-62);
}

/* ── lg (로그인 화면) = md 의 1.25배 ─────────────── */
.field.lg {
  gap: 12px;
}
.field.lg .label {
  font-size: 19.5px;
}
.field.lg .optional {
  font-size: 18px;
}
.field.lg .input-box {
  gap: 12px;
  height: 60px;
  padding: 21px 24px;
  border-width: 1.5px;
  border-radius: 18px;
}
.field.lg .input {
  font-size: 21px;
}
.field.lg .helper {
  font-size: 18px;
}
</style>
