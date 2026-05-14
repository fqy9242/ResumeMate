<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>项目经历</h1>
      <p>详细描述您的项目经验，使用AI助手优化表达，突出核心贡献。</p>
    </div>
    <article class="glass-card project-card">
      <div class="project-head">
        <div>
          <h2>{{ project.name }} <span>{{ project.role }}</span></h2>
          <p><Icon name="calendar" :size="18" />{{ project.period }}</p>
        </div>
        <div class="project-actions">
          <button><Icon name="edit" :size="24" /></button>
          <button><Icon name="trash" :size="24" /></button>
        </div>
      </div>
      <div class="chip-row">
        <span v-for="tag in project.tags" :key="tag" class="blue-chip">{{ tag }}</span>
      </div>
      <div class="project-section">
        <h3>项目描述</h3>
        <p class="boxed-text">{{ project.description }}</p>
      </div>
      <div class="split-grid">
        <div class="project-section">
          <h3>核心职责</h3>
          <ul class="boxed-list">
            <li v-for="item in project.responsibilities" :key="item">{{ item }}</li>
          </ul>
        </div>
        <div class="project-section">
          <h3>项目亮点</h3>
          <ul class="boxed-list">
            <li v-for="item in project.highlights" :key="item">{{ item }}</li>
          </ul>
        </div>
      </div>
      <div class="project-footer">
        <button class="primary-button"><Icon name="sparkle" :size="22" />AI 优化项目描述</button>
      </div>
    </article>
    <button class="add-dashed-card">
      <span><Icon name="plus" :size="30" /></span>
      <strong>添加项目经历</strong>
      <p>丰富项目经验，提升匹配成功率</p>
    </button>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { project } from '../data'
</script>
