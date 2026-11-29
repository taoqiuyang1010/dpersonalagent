export interface AdminUser {
  id: string
  login: string
  orgId: string
}

export interface AdminTokenResponse {
  accessToken: string
  expiresIn: number
  user: AdminUser
}
