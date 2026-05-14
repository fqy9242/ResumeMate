<template>
  <section class="page-container">
    <div class="page-heading horizontal">
      <div>
        <h1>技能与特长</h1>
        <p>管理并评估您的专业技能，AI将据此为您匹配最合适的岗位机会。</p>
      </div>
      <button class="outline-button"><Icon name="sparkle" :size="18" />AI 技能提取</button>
    </div>
    <div class="skills-layout">
      <aside class="skill-editor">
        <section class="glass-card add-skill-card">
          <h2><Icon name="plus" :size="26" />添加新技能</h2>
          <label class="field">
            <span>技能名称</span>
            <input placeholder="例如：React, Python, 数据分析" />
          </label>
          <label class="field">
            <span>分类</span>
            <select>
              <option>选择分类</option>
              <option>前端开发</option>
              <option>后端开发</option>
              <option>数据库</option>
              <option>DevOps / 部署</option>
              <option>UI/UX 设计</option>
              <option>项目管理</option>
              <option>其他</option>
            </select>
          </label>
          <div class="skill-slider">
            <div class="card-line"><span>熟练度评估</span><b>精通 (85%)</b></div>
            <input type="range" min="0" max="100" value="85" />
            <div class="slider-labels"><span>了解</span><span>熟悉</span><span>掌握</span><span>精通</span></div>
          </div>
          <button class="primary-button block"><Icon name="save" :size="22" />保存技能</button>
        </section>
        <section class="ai-suggestion">
          <h3><Icon name="lightbulb" :size="22" />AI 建议</h3>
          <p>根据您的目标岗位 "高级前端工程师"，建议补充以下热门技能：</p>
          <div class="chip-row">
            <button class="pill-button"><Icon name="plus" :size="16" />TypeScript</button>
            <button class="pill-button"><Icon name="plus" :size="16" />Next.js</button>
          </div>
        </section>
      </aside>
      <section class="skill-groups">
        <article v-for="group in skillGroups" :key="group.title" class="glass-card skill-group-card">
          <div class="skill-group-head">
            <h2><Icon :name="group.icon" :size="28" />{{ group.title }}</h2>
            <span>{{ group.count }}</span>
          </div>
          <div v-for="skill in group.skills" :key="skill.name" class="skill-row">
            <div class="card-line">
              <strong>{{ skill.name }}</strong>
              <span>{{ skill.level }}</span>
            </div>
            <div class="meter-track"><span :style="progressStyle(skill.percent)"></span></div>
          </div>
        </article>
      </section>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { skillGroups } from '../data'

const progressStyle = (value) => ({ width: `${value}%` })
</script>
