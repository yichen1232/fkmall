import { ref } from 'vue'

/**
 * AI 导购客服面板开关（全站共用）
 *
 * SideToolbar 的“客服”按钮和悬浮按钮都通过这里打开同一个聊天面板。
 */
export const assistantOpen = ref(false)

export function openAssistant() {
  assistantOpen.value = true
}

export function closeAssistant() {
  assistantOpen.value = false
}

export function toggleAssistant() {
  assistantOpen.value = !assistantOpen.value
}
