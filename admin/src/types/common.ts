/** 通用分页结果（后端 PageResult<T> 的镜像） */
export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  size: number
}
