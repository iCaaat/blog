export const defaultPlatforms = ['Windows', 'Linux', 'Android', 'macOS', '浏览器']

export function splitPlatforms(value = '') {
  return [...new Set((value ?? '').split(/[,，、]/).map((part) => part.trim()).filter(Boolean))]
}
