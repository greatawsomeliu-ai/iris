export interface FileUploadResult {
  fileId: number
  fileNo: string
  originalName: string
  fileSize: number
  contentType?: string
  objectKey: string
  accessUrl: string
  createTime?: string
  /** true when server reused an existing same-content file for this user */
  uploaderId?: number
  uploaderName?: string
  reused?: boolean
}

export interface DocumentItem {
  id: number
  docNo: string
  title: string
  fileId: number
  docType: string
  status: string
  ownerId: number
  ownerName: string
  currentReviewId?: number
  createTime?: string
  updateTime?: string
}

export interface DocReviewTask {
  id: number
  reviewNo: string
  documentId: number
  documentTitle?: string
  fileId?: number
  docType?: string
  status: string
  submitterId: number
  submitterName?: string
  reviewerId?: number
  reviewerName?: string
  comment?: string
  submitTime?: string
  finishTime?: string
}

export interface DocReviewLog {
  id: number
  reviewId: number
  documentId: number
  action: string
  operatorId: number
  operatorName?: string
  remark?: string
  createTime?: string
}

export interface TicketItem {
  id: number
  ticketNo: string
  title: string
  content?: string
  ticketType: string
  priority: string
  status: string
  fileId?: number
  fileIds?: number[]
  applicantId: number
  applicantName?: string
  currentReviewId?: number
  createTime?: string
  updateTime?: string
}

export interface TicketFileReview {
  id?: number
  ticketId?: number
  reviewId?: number
  fileId: number
  fileName?: string
  result?: string
  opinion?: string
  relevanceOk?: boolean | null
  createTime?: string
}

export interface TicketReviewTask {
  id: number
  reviewNo: string
  ticketId: number
  ticketNo?: string
  ticketTitle?: string
  content?: string
  ticketType?: string
  priority?: string
  ticketStatus?: string
  fileId?: number
  fileIds?: number[]
  applicantId?: number
  applicantName?: string
  status: string
  stage?: string
  submitterId: number
  submitterName?: string
  reviewerId?: number
  reviewerName?: string
  comment?: string
  submitTime?: string
  finishTime?: string
  fileReviews?: TicketFileReview[]
}

export interface TicketLog {
  id: number
  reviewId: number
  ticketId: number
  action: string
  operatorId: number
  operatorName?: string
  remark?: string
  createTime?: string
}