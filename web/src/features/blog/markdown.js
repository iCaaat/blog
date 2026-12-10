import MarkdownIt from 'markdown-it'

const markdown = new MarkdownIt({ html: false, linkify: true, breaks: true })
const imageReference = /^article-image:([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})$/
const renderImage = markdown.renderer.rules.image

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
