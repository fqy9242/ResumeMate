<template>
  <section class="page-container optimize-page">
    <div class="page-heading optimize-heading">
      <h1><Icon name="sparkle" :size="34" />AI 优化建议</h1>
      <p>基于您提供的目标岗位（JD）深度分析，AI 扫描出以下可优化的简历节点。采纳这些建议预计能提升简历的专业度与匹配度。</p>
    </div>
    <div class="suggestion-list">
      <article v-for="item in optimizeSuggestions" :key="item.tag" class="suggestion-card">
        <div class="suggestion-main">
          <div class="suggestion-tag" :class="`tone-${item.tone}`">
            <Icon :name="item.icon" :size="18" />{{ item.tag }}
          </div>
          <p>{{ item.desc }}</p>
          <div class="compare-grid">
            <div class="compare-box original">
              <h3><Icon name="history" :size="18" />原内容</h3>
              <p>{{ item.original }}</p>
            </div>
            <div class="compare-box optimized">
              <h3><Icon name="sparkle" :size="18" />优化后内容</h3>
              <p>{{ item.optimized }}</p>
            </div>
          </div>
        </div>
        <div class="suggestion-action">
          <button class="primary-button"><Icon name="check" :size="24" />一键应用</button>
        </div>
      </article>
    </div>
    <div class="floating-footer">
      <button class="outline-button" @click="go('preview')"><Icon name="check" :size="20" />全部应用并预览</button>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { optimizeSuggestions } from '../data'
import { useRouter } from 'vue-router'

const router = useRouter()
const go = (target) => router.push('/' + target)
</script>
