import http, { ApiResult } from './http'
import { UserVO } from './auth'

export interface UploadResult {
  url: string
  name: string
}

/** 获取当前用户资料 */
export function getMe(): Promise<ApiResult<UserVO>> {
  return http.get('/auth/me') as unknown as Promise<ApiResult<UserVO>>
}

/** 修改密码 */
export function changePassword(params: { oldPassword: string; newPassword: string }): Promise<ApiResult<null>> {
  return http.post('/auth/change-password', params) as unknown as Promise<ApiResult<null>>
}

/** 保存头像 URL */
export function updateAvatar(params: { avatarUrl: string }): Promise<ApiResult<UserVO>> {
  return http.post('/auth/avatar', params) as unknown as Promise<ApiResult<UserVO>>
}

/** 更新个人资料（昵称） */
export function updateProfile(params: { nickname: string }): Promise<ApiResult<UserVO>> {
  return http.post('/auth/profile', params) as unknown as Promise<ApiResult<UserVO>>
}

/** 上传图片到图床（file 服务） */
export function uploadFile(file: File): Promise<ApiResult<UploadResult>> {
  const fd = new FormData()
  fd.append('file', file)
  return http.post('/file/upload', fd) as unknown as Promise<ApiResult<UploadResult>>
}
