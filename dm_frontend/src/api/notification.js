// ────────────────────────────────────────────────────────────
// 알림 API 모음 (백엔드 notification-controller 와 1:1 대응)
//
// 응답 봉투 { code, message, data } 에서 data 만 꺼내 돌려준다.
// 실패하면 client.js 가 ApiError 를 던진다.
// ────────────────────────────────────────────────────────────

import { api } from './client'

/**
 * 알림 목록 — GET /notifications
 * @returns {Promise<Array<{notificationId: number, title: string, content: string,
 *   link: string, type: string, createdAt: string}>>}
 */
export async function getNotifications() {
  const body = await api.get('/notifications')
  return body.data ?? []
}

/** 알림 하나 읽음 처리 — PATCH /notifications/{id}/read */
export function markNotificationRead(notificationId) {
  return api.patch(`/notifications/${notificationId}/read`)
}

/** 모든 알림 읽음 처리 — PATCH /notifications/read-all */
export function markAllNotificationsRead() {
  return api.patch('/notifications/read-all')
}

/** 알림 삭제 — DELETE /notifications/{id} */
export function deleteNotification(notificationId) {
  return api.delete(`/notifications/${notificationId}`)
}
