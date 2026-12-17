import assert from 'node:assert/strict'
import test from 'node:test'
import { articleImageIds, renderArticle, renderMarkdown } from '../src/features/blog/markdown.js'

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
  assert.equal((renderArticle(source, () => 'blob:preview').html.match(/src="blob:preview"/g) ?? []).length, 2)
})

test('article headings get unique readable anchors and wide tables have a scroll container', () => {
  const article = renderArticle('## 数据迁移\n\n### 使用 `SRC_`\n\n## 数据迁移\n\n| 环节 | 说明 |\n| --- | --- |\n| 源端 | 转换 |')
  assert.deepEqual(article.headings, [
    { id: 'section-数据迁移', title: '数据迁移', level: 2 },
    { id: 'section-使用-src', title: '使用 SRC_', level: 3 },
    { id: 'section-数据迁移-2', title: '数据迁移', level: 2 },
  ])
  assert.match(article.html, /id="section-数据迁移-2"/)
  assert.match(article.html, /<div class="article-table"[^>]*><table>/)
  assert.match(article.html, /<\/table>\s*<\/div>/)
  assert.deepEqual(renderArticle('正文内容').headings, [])
})
