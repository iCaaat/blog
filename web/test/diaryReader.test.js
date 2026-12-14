import test from 'node:test'
import assert from 'node:assert/strict'
import { diaryIndex, diaryMonths, readingEntry } from '../src/features/diary/diaryReader.js'

test('published diary replaces a same-day example and withdrawal restores the example', () => {
  const samples = [{ date: '2026-12-08', title: '示例' }]
  const real = { date: '2026-12-08', title: '已发布' }
  const entries = diaryIndex(samples, [real, { date: '2026-12-11' }, { date: '2026-11-30' }])
  assert.deepEqual(entries.map(row => row.date), ['2026-12-11', '2026-12-08', '2026-11-30'])
  assert.equal(entries[1], real)
  assert.deepEqual([...diaryMonths(entries).keys()], ['2026-12', '2026-11'])
  assert.equal(diaryIndex(samples, [])[0].title, '示例')
})

test('diary reading preserves single newlines and splits blank lines without parsing HTML', () => {
  const entry = readingEntry({ body: '一行\r\n下一行\r\n\r\n下一段\n \n<b>文字</b>' })
  assert.deepEqual(entry.paragraphs, ['一行\r\n下一行', '下一段', '<b>文字</b>'])
})
