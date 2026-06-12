<template>
  <div class="resume-miniature" :class="{ large, wide }">
    <div class="miniature-paper" :class="{ unavailable: imageFailed }">
      <img
        v-if="thumbnailUrl && !imageFailed"
        :src="thumbnailUrl"
        :alt="`${displayName} 的真实简历缩略图`"
        loading="lazy"
        @error="imageFailed = true"
      />
      <div v-else class="miniature-unavailable">
        <Icon name="pdf" :size="32" />
        <strong>暂无真实缩略图</strong>
        <span>{{ unavailableText }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { api } from '../api'
import Icon from './Icon.vue'

const props = defineProps({
  item: {
    type: Object,
    required: true,
  },
  large: {
    type: Boolean,
    default: false,
  },
  wide: {
    type: Boolean,
    default: false,
  },
})

const imageFailed = ref(false)

const displayName = computed(() => props.item?.resume?.name || props.item?.name || '未命名简历')
const thumbnailVersion = computed(() => encodeURIComponent(props.item?.updatedAt || props.item?.createdAt || ''))
const thumbnailUrl = computed(() => {
  if (!props.item?.id) return ''
  const url = api.publicResumeDocumentThumbnailUrl(props.item.id)
  return thumbnailVersion.value ? `${url}?v=${thumbnailVersion.value}` : url
})
const unavailableText = computed(() => {
  const filename = props.item?.fileName || ''
  if (filename.toLowerCase().endsWith('.pdf') || String(props.item?.contentType || '').includes('pdf')) {
    return '图片生成失败，请打开详情查看。'
  }
  return '非 PDF 原始文件无法生成真实页面图。'
})

watch(
  () => props.item?.id,
  () => {
    imageFailed.value = false
  }
)
</script>

<style scoped>
.resume-miniature {
  width: 188px;
  max-width: 100%;
}

.resume-miniature.wide {
  width: 100%;
}

.resume-miniature.large {
  width: 260px;
}

.miniature-paper {
  aspect-ratio: 210 / 297;
  overflow: hidden;
  background: #fff;
  border: 1px solid #cfd8e6;
  border-radius: 8px;
  box-shadow: 0 16px 34px rgba(15, 23, 42, 0.14);
}

.miniature-paper img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: top center;
}

.miniature-paper.unavailable {
  display: grid;
  place-items: center;
  background: #f8fafc;
}

.miniature-unavailable {
  display: flex;
  align-items: center;
  flex-direction: column;
  gap: 8px;
  padding: 18px;
  color: #64748b;
  text-align: center;
}

.miniature-unavailable strong {
  color: #1f2937;
  font-size: 15px;
}

.miniature-unavailable span {
  color: #64748b;
  font-size: 12px;
  line-height: 1.5;
}
</style>
