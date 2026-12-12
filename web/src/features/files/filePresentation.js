import { File, FileCode, FileText, Image } from '@lucide/vue'

export const fileTypes = {
  markdown: { label: 'Markdown', icon: FileCode },
  text: { label: '文本文档', icon: FileText },
  pdf: { label: 'PDF 文档', icon: FileText },
  image: { label: '图片', icon: Image },
  file: { label: '文件', icon: File },
}

export function formatFile(file) {
  const type = file.contentType
  const kind = type.startsWith('image/') ? 'image'
    : type === 'application/pdf' ? 'pdf'
      : file.name.toLowerCase().endsWith('.md') ? 'markdown'
        : type.startsWith('text/') ? 'text' : 'file'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  let bytes = file.sizeBytes
  let unit = 0
  while (bytes >= 1024 && unit < units.length - 1) {
    bytes /= 1024
    unit += 1
  }
  return {
    ...file, kind, size: `${Number(bytes.toFixed(unit ? 1 : 0))} ${units[unit]}`,
    modified: file.updatedAt.slice(0, 10),
    access: file.visibility === 'PUBLIC' ? '公开' : '私有',
  }
}

export function saveFileDownload(blob, name) {
  const url = URL.createObjectURL(blob)
  try {
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = name
    anchor.click()
  } finally {
    setTimeout(() => URL.revokeObjectURL(url), 60_000)
  }
}
