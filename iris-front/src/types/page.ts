export interface PageQuery {
  pageNo?: number
  pageSize?: number
}

export interface PageResult<T> {
  list: T[]
  total: number
  pageNo: number
  pageSize: number
}