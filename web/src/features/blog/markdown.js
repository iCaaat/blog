import MarkdownIt from 'markdown-it'

const markdown = new MarkdownIt({ html: false, linkify: true, breaks: true })
const imageReference = /^article-image:([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})$/
const renderImage = markdown.renderer.rules.image

markdown.renderer.rules.table_open = (tokens, index, options, context, renderer) => {
  const table = renderer.renderToken(tokens, index, options)
  return context.article ? '<div class="article-table" role="region" aria-label="表格" tabindex="0">' + table : table
}
markdown.renderer.rules.table_close = (tokens, index, options, context, renderer) => {
  const table = renderer.renderToken(tokens, index, options)
  return context.article ? table + '</div>' : table
}

function imageId(token) {
  return token.attrGet('src')?.match(imageReference)?.[1]
}

markdown.renderer.rules.image = (tokens, index, options, context, renderer) => {
  const token = tokens[index]
  const id = imageId(token)
  if (id) {
    const url = context.resolveImage?.(id)
    if (url) token.attrSet('src', url)
    else token.attrs = token.attrs.filter(([name]) => name !== 'src')
  }
  return renderImage(tokens, index, options, context, renderer)
}

export function articleImageIds(source) {
  const images = new Set()
  for (const block of markdown.parse(source ?? '', {})) {
    for (const token of block.children ?? []) {
      if (token.type !== 'image') continue
      const id = imageId(token)
      if (id) images.add(id)
    }
  }
  return [...images]
}

export function renderMarkdown(source, resolveImage) {
  return markdown.render(source ?? '', { resolveImage })
}

export function renderArticle(source, resolveImage) {
  const context = { resolveImage, article: true }
  const tokens = markdown.parse(source ?? '', context)
  const headings = []
  const usedIds = new Set()
  for (let index = 0; index < tokens.length; index++) {
    const token = tokens[index]
    if (token.type !== 'heading_open') continue
    const inline = tokens[index + 1]
    const title = inline.children.map(child => {
      if (['text', 'code_inline', 'image'].includes(child.type)) return child.content
      if (['softbreak', 'hardbreak'].includes(child.type)) return ' '
      return ''
    }).join('').trim()
    const slug = title.normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, '-').replace(/^-|-$/g, '')
    const base = `section-${slug || 'heading'}`
    let id = base
    let suffix = 2
    while (usedIds.has(id)) id = `${base}-${suffix++}`
    usedIds.add(id)
    token.attrSet('id', id)
    headings.push({ id, title: title || '未命名章节', level: Number(token.tag.slice(1)) })
  }
  return { html: markdown.renderer.render(tokens, markdown.options, context), headings }
}
