import { getJson, postJson, putJson } from './http'
import type { DocReviewLog, DocReviewTask, DocumentItem } from '@/types/biz'
import type { PageQuery, PageResult } from '@/types/page'

export interface DocReviewPageQuery extends PageQuery {
  reviewNo?: string
  documentTitle?: string
}

export function createDocument(data: { title: string; fileId: number; docType?: string }) {
  return postJson<DocumentItem>('/document', data)
}

export function updateDocument(
  id: number,
  data: { title: string; fileId: number; docType?: string },
) {
  return putJson<DocumentItem>(`/document/${id}`, data)
}

export function getDocument(id: number) {
  return getJson<DocumentItem>(`/document/${id}`)
}

export function listMyDocuments() {
  return getJson<DocumentItem[]>('/document/mine')
}

export interface DocumentPageQuery extends PageQuery {
  docNo?: string
  title?: string
  status?: string
  ownerName?: string
}

export function pageAdminDocuments(query: DocumentPageQuery = {}) {
  return getJson<PageResult<DocumentItem>>('/document/admin/page', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    docNo: query.docNo,
    title: query.title,
    status: query.status,
    ownerName: query.ownerName,
  })
}

export function submitDocument(id: number) {
  return postJson<DocumentItem>(`/document/${id}/submit`)
}

export function cancelDocument(id: number) {
  return postJson<DocumentItem>(`/document/${id}/cancel`)
}

export function archiveDocument(id: number) {
  return postJson<DocumentItem>(`/document/${id}/archive`)
}

export function pageDocumentTodo(query: DocReviewPageQuery = {}) {
  return getJson<PageResult<DocReviewTask>>('/document/review/todo', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    reviewNo: query.reviewNo,
    documentTitle: query.documentTitle,
  })
}

export function pageDocumentApproved(query: DocReviewPageQuery = {}) {
  return getJson<PageResult<DocReviewTask>>('/document/review/approved', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    reviewNo: query.reviewNo,
    documentTitle: query.documentTitle,
  })
}

export function pageDocumentReviewHistory(query: DocReviewPageQuery = {}) {
  return getJson<PageResult<DocReviewTask>>('/document/review/history', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    reviewNo: query.reviewNo,
    documentTitle: query.documentTitle,
  })
}

export function getDocumentReview(reviewId: number) {
  return getJson<DocReviewTask>(`/document/review/${reviewId}`)
}

export function approveDocumentReview(reviewId: number, comment?: string) {
  return postJson<DocReviewTask>(`/document/review/${reviewId}/approve`, { comment })
}

export function rejectDocumentReview(reviewId: number, comment: string) {
  return postJson<DocReviewTask>(`/document/review/${reviewId}/reject`, { comment })
}

export function listDocumentLogs(id: number) {
  return getJson<DocReviewLog[]>(`/document/${id}/logs`)
}