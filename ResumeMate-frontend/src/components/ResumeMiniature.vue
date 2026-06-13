<template>
  <div class="resume-miniature" :class="{ large, wide }">
    <div class="miniature-paper" :class="{ unavailable: imageFailed || !thumbnailUrl }">
      <img
        v-if="thumbnailUrl && !imageFailed"
        :src="thumbnailUrl"
        :alt="`${displayName} 的真实简历缩略图`"
        loading="lazy"
        @error="imageFailed = true"
      />
      <div v-else class="miniature-unavailable">
        <Icon :name="placeholderIcon" :size="32" />
        <strong>{{ placeholderTitle }}</strong>
        <span>{{ placeholderText }}</span>
        <div class="miniature-lines" aria-hidden="true">
          <i></i>
          <i></i>
          <i></i>
        </div>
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
const fileName = computed(() => String(props.item?.fileName || '').toLowerCase())
const contentType = computed(() => String(props.item?.contentType || '').toLowerCase())
const isPdfArchive = computed(() => fileName.value.endsWith('.pdf') || contentType.value.includes('pdf'))
const thumbnailUrl = computed(() => {
  if (!props.item?.id || !isPdfArchive.value) return ''
  const url = api.publicResumeDocumentThumbnailUrl(props.item.id)
  return thumbnailVersion.value ? `${url}?v=${thumbnailVersion.value}` : url
})
const placeholderIcon = computed(() => (isPdfArchive.value ? 'pdf' : 'document'))
const placeholderTitle = computed(() => (isPdfArchive.value ? '简历预览' : '文档简历'))
const placeholderText = computed(() => (
  isPdfArchive.value
    ? '预览暂不可用，可进入详情查看完整内容。'
    : '当前文件类型暂不支持图片预览。'
))

watch(
  () => [props.item?.id, props.item?.updatedAt],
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

.miniature-lines {
  width: min(100%, 112px);
  display: grid;
  gap: 6px;
  margin-top: 4px;
}

.miniature-lines i {
  height: 5px;
  border-radius: 999px;
  background: #dbeafe;
}

.miniature-lines i:nth-child(2) {
  width: 78%;
}

.miniature-lines i:nth-child(3) {
  width: 54%;
}
</style>
