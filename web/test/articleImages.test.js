import assert from 'node:assert/strict'
import test from 'node:test'
import { articleImageIds, renderMarkdown } from '../src/features/blog/markdown.js'

const id = 'b3000000-0000-4000-8000-000000000001'
const ignored = 'b3000000-0000-4000-8000-000000000002'
const source = [
  `![说明](article-image:${id})`,
  `![重复][photo]\n\n[photo]: article-image:${id}`,
  `[普通链接](article-image:${ignored})`,
  `\`![代码示例](article-image:${ignored})\``,
  '![外链](https://example.com/image.png)',
].join('\n\n')

test('collects unique IDs from rendered article images only', () => {
  assert.deepEqual(articleImageIds(source), [id])
})

test('resolves article images for the current view without changing ordinary images', () => {
  const result = renderMarkdown(source, () => 'blob:preview')
  assert.equal((result.match(/src="blob:preview"/g) ?? []).length, 2)
  assert.match(result, /src="https:\/\/example.com\/image.png"/)
  assert.doesNotMatch(renderMarkdown(source), /src="article-image:/)
})
