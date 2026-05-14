<template>
  <section class="resume-stage">
    <ResumeDocument :resume="exportResume" export-mode />
  </section>
</template>
<script setup>
import ResumeDocument from '../components/ResumeDocument.vue'
import { exportResume } from '../data'
</script>
