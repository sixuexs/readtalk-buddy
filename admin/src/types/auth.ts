export interface LoginResult {
  token: string
  username: string
  /** epoch 毫秒 */
  expiresAt: number
}
