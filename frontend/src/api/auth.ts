import http, { ApiResult } from './http'

export interface LoginParams {
  username: string
  password: string
}

export interface RegisterParams {
  username: string
  password: string
  nickname?: string
}

export interface UserVO {
  id: number
  username: string
  nickname: string
  avatarUrl: string | null
}

export interface LoginResponse {
  token: string
  user: UserVO
}

export function login(params: LoginParams): Promise<ApiResult<LoginResponse>> {
  return http.post('/auth/login', params) as unknown as Promise<ApiResult<LoginResponse>>
}

export function register(params: RegisterParams): Promise<ApiResult<UserVO>> {
  return http.post('/auth/register', params) as unknown as Promise<ApiResult<UserVO>>
}

export function logout(): Promise<ApiResult<void>> {
  return http.post('/auth/logout') as unknown as Promise<ApiResult<void>>
}
