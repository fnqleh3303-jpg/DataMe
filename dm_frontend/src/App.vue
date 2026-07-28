<!--
  App.vue = "건물 전체(최상위 껍데기)"
  공통 레이아웃으로 감싸고, 그 안에 현재 주소에 맞는 페이지(RouterView)를 그린다.
-->
<script setup>
import { RouterView } from 'vue-router'
import DefaultLayout from '@/layouts/DefaultLayout.vue'
</script>

<template>
  <DefaultLayout>
    <RouterView />
  </DefaultLayout>
</template>
