<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>基础档案</h1>
      <p>完善您的个人信息，AI 将为您量身定制简历内容。</p>
    </div>
    <div class="two-column-layout">
      <form class="glass-card form-card">
        <div class="form-grid">
          <label class="field">
            <span>姓名 <b>*</b></span>
            <input v-model="profile.name" placeholder="请输入您的真实姓名" />
          </label>
          <label class="field">
            <span>性别</span>
            <select v-model="profile.gender">
              <option>请选择性别</option>
              <option>男</option>
              <option>女</option>
            </select>
          </label>
          <label class="field">
            <span>出生日期</span>
            <input v-model="profile.birthDate" type="text" placeholder="mm/dd/yyyy" />
          </label>
          <label class="field">
            <span>手机号码 <b>*</b></span>
            <input v-model="profile.phone" placeholder="请输入11位手机号" />
          </label>
          <label class="field full">
            <span>电子邮箱 <b>*</b></span>
            <input v-model="profile.email" placeholder="example@email.com" />
          </label>
          <label class="field">
            <span>最高学历 <b>*</b></span>
            <select v-model="profile.education">
              <option>请选择学历</option>
              <option>本科</option>
              <option>硕士</option>
              <option>博士</option>
              <option>其他</option>
            </select>
          </label>
          <label class="field">
            <span>毕业院校 <b>*</b></span>
            <input v-model="profile.school" placeholder="请输入学校全称" />
          </label>
          <label class="field">
            <span>所学专业 <b>*</b></span>
            <input v-model="profile.major" placeholder="请输入专业名称" />
          </label>
          <label class="field">
            <span>求职意向</span>
            <input v-model="profile.targetRole" placeholder="例如：前端开发工程师、产品经理" />
          </label>
          <label class="field full">
            <span class="field-title">
              自我介绍
              <button type="button" class="small-link"><Icon name="edit-note" :size="18" />AI 帮我写</button>
            </span>
            <textarea v-model="profile.introduction" placeholder="简述您的核心优势、工作态度及职业规划..."></textarea>
          </label>
        </div>
        <div class="form-actions">
          <button type="button" class="ghost-button">取消</button>
          <button type="button" class="primary-button" @click="saveAndContinue">保存并继续</button>
        </div>
      </form>

      <aside class="insight-column">
        <section class="ai-card gradient-card">
          <div class="ai-card-title">
            <span class="tone-badge tone-blue"><Icon name="robot" :size="24" /></span>
            <h2>AI 洞察与建议</h2>
          </div>
          <div class="mini-panel">
            <h3><Icon name="lightbulb" :size="18" />填写策略</h3>
            <p>在“自我介绍”部分，建议您重点 <strong>突出您的专业优势</strong>。结合您填写的求职意向，系统检测到量化数据能显著提升简历吸引力。</p>
          </div>
          <div class="mini-panel">
            <h3><Icon name="edit-note" :size="18" />话术参考</h3>
            <ul>
              <li>"具备扎实的[专业]理论基础..."</li>
              <li>"曾主导完成[项目]，效率提升..."</li>
              <li>"对[行业趋势]有深入研究..."</li>
            </ul>
          </div>
          <button class="outline-button wide"><Icon name="magic" :size="20" />AI 一键诊断当前填写内容</button>
        </section>
        <section class="glass-card progress-card">
          <div class="card-line">
            <strong>资料完整度</strong>
            <b>45%</b>
          </div>
          <div class="meter-track"><span style="width: 45%"></span></div>
          <p>完善基础信息可提升简历匹配精度</p>
        </section>
      </aside>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const go = (target) => router.push('/' + target)
const profile = ref({
  name: '',
  gender: '请选择性别',
  birthDate: '',
  phone: '',
  email: '',
  education: '请选择学历',
  school: '',
  major: '',
  targetRole: '',
  introduction: '',
})

const saveAndContinue = async () => {
  try {
    profile.value = await api.saveProfile(profile.value)
  } catch (error) {
    console.warn('Failed to save profile', error)
  }
  go('projects')
}

onMounted(async () => {
  try {
    profile.value = await api.getProfile()
  } catch (error) {
    console.warn('Failed to load profile', error)
  }
})
</script>
