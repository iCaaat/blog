// Only local diary media have special meaning. Preserve ordinary text, punctuation and line breaks.
const media = /!\[((?:[^\[\]\\\r\n]|\\[\\\[\]]){0,120})\]\(diary-(photo|sticker):([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})(?:\?style=([a-z-]{1,20}))?\)/gu

// Static site artwork is restricted to the bundled assets and must occupy its own paragraph.
const artwork = /^!\[([^\[\]\r\n]{0,120})\]\(diary-art:(forest|notebook|river|flowers|lamp)\)$/u

export const PHOTO_STYLES = [
  { id: 'tape', label: '胶带手账' },
  { id: 'polaroid', label: '拍立得' },
  { id: 'clean', label: '简洁无框' },
  { id: 'film', label: '复古胶片' },
  { id: 'card', label: '角贴相卡' },
]

const explicitPhotoStyles = new Set(['polaroid', 'clean', 'film', 'card'])
const allPhotoStyles = new Set(PHOTO_STYLES.map(item => item.id))

export function diaryMediaReference(kind, id, caption, style = '') {
  const label = caption.replace(/[\\\[\]]/g, '\\$&')
  const suffix = kind === 'photo' && explicitPhotoStyles.has(style) ? `?style=${style}` : ''
  return `![${label}](diary-${kind}:${id}${suffix})`
}

export function diaryImageIds(body) {
  return new Set(Array.from(body.matchAll(media), match => match[3]))
}

export function diaryExcerpt(body) {
  return body.replace(media, (_, label, type) => label || (type === 'photo' ? '〔图片〕' : '〔表情包〕'))
    .split(/\r?\n\s*\r?\n/).map(p => p.replace(artwork, '〔$1〕')).join(' ').trim().slice(0, 80)
}

export function diaryBlocks(paragraphs) {
  const blocks = []
  for (const paragraph of paragraphs) {
    const art = artwork.exec(paragraph)
    if (art) {
      blocks.push({ type: 'art', name: art[2], alt: art[1] })
      continue
    }
    let parts = []
    let cursor = 0
    for (const match of paragraph.matchAll(media)) {
      if (match.index > cursor) parts.push({ text: paragraph.slice(cursor, match.index) })
      const [, label, type, id, rawStyle] = match
      const caption = label.replace(/\\([\\\[\]])/g, '$1')
      const image = { type, id, caption }
      if (type === 'photo') {
        if (rawStyle && allPhotoStyles.has(rawStyle)) image.style = rawStyle
        if (parts.length) blocks.push({ parts })
        blocks.push(image)
        parts = []
      } else {
        parts.push(image)
      }
      cursor = match.index + match[0].length
    }
    if (cursor < paragraph.length) parts.push({ text: paragraph.slice(cursor) })
    if (parts.length) blocks.push({ parts })
  }
  return blocks
}
