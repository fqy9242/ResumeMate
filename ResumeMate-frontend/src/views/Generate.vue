<template>
  <section class="page-container generation-page">
    <div class="generation-layout">
      <aside class="template-panel">
        <div class="page-heading compact-heading">
          <h1>模板选择</h1>
          <p>选择最适合您目标岗位的简历风格</p>
        </div>
        <button
          v-for="template in templates"
          :key="template.title"
          class="template-card"
          :class="{ active: template.active }"
        >
          <span class="quick-icon"><Icon :name="template.icon" :size="24" /></span>
          <span>
            <strong>{{ template.title }}</strong>
            <small>{{ template.desc }}</small>
          </span>
          <Icon v-if="template.active" name="check" :size="22" />
        </button>
        <section class="glass-card progress-card">
          <div class="card-line"><span>当前解析进度</span><b>100%</b></div>
          <div class="meter-track"><span style="width: 100%"></span></div>
          <button class="primary-button block"><Icon name="sparkle" :size="20" />点击生成简历</button>
        </section>
      </aside>
      <section class="generated-preview">
        <div class="preview-tip"><Icon name="eye" :size="18" />AI 生成结果实时预览</div>
        <ResumeDocument :resume="resumePreview" compact />
      </section>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import ResumeDocument from '../components/ResumeDocument.vue'
import { templates, resumePreview } from '../data'
</script>
