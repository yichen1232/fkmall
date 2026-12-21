import { ref } from 'vue'

/**
 * AI 导购客服面板开关（全站共用）
 *
 * SideToolbar 的“AI客服”按钮通过这里打开聊天面板（全站唯一入口）。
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
