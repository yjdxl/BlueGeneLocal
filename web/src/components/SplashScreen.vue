<script setup lang="ts">
const iconUrl = new URL('icons/icon-192.png', document.baseURI).href
</script>

<template>
  <div class="boot-screen">
    <div class="boot-logo">
      <img :src="iconUrl" alt="BlueGeneLocal" />
    </div>
    <h1>BlueGeneLocal</h1>
    <p>正在准备本地题库与离线缓存…</p>
    <span class="spinner" aria-hidden="true"></span>
  </div>
</template>