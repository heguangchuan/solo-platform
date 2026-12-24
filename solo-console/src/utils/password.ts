export const PASSWORD_RULE_TEXT = '长度 8-32 位，需包含大写字母、小写字母、数字、特殊字符中的至少 3 类，不得包含空格'

/** 与后端 PasswordUtils.requireStrong 保持一致。 */
export const isStrongPassword = (value: string) => {
  if (!/^\S{8,32}$/.test(value)) return false
  const kinds = [/[A-Z]/, /[a-z]/, /\d/, /[^A-Za-z0-9]/]
  return kinds.filter((pattern) => pattern.test(value)).length >= 3
}
