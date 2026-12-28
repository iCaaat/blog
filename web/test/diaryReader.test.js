import test from 'node:test'
import assert from 'node:assert/strict'
import { diaryBlocks, diaryImageIds, diaryMediaReference } from '../src/features/diary/diaryMedia.js'
import { diaryMonths, readingEntry } from '../src/features/diary/diaryReader.js'

test('only supported public weather effects reach the reader', () => {
  for (const weatherEffect of ['sun', 'cloud', 'fog', 'rain', 'snow']) {
    assert.equal(readingEntry({ body: '', weatherEffect }).weatherEffect, weatherEffect)
  }
  for (const weatherEffect of [undefined, null, 'unknown', 'rain snow']) {
    assert.equal(readingEntry({ body: '', weatherEffect }).weatherEffect, null)
  }
})

test('reader retains the saved location and temperatures and supports days without weather', () => {
  const weather = { city: '深圳', description: '小雨', lowTemp: 14, highTemp: 22.5 }
  assert.deepEqual(readingEntry({ body: '', weather, weatherEffect: 'rain' }).weather, weather)
  assert.equal(readingEntry({ body: '' }).weather, null)
})

test('only published days appear in the monthly index', () => {
  const entries = [{ date: '2026-12-11' }, { date: '2026-12-08' }, { date: '2026-11-30' }]
  const months = diaryMonths(entries)
  assert.deepEqual([...months.keys()], ['2026-12', '2026-11'])
  assert.deepEqual(months.get('2026-12'), entries.slice(0, 2))
  assert.equal(diaryMonths([]).size, 0)
})

test('editable site artwork uses only bundled images in standalone paragraphs', () => {
  for (const name of ['forest', 'notebook', 'river', 'flowers', 'lamp']) {
    const token = `![配图](diary-art:${name})`
    assert.deepEqual(diaryBlocks([token]), [{ type: 'art', name, alt: '配图' }])
    assert.equal(diaryImageIds(token).size, 0)
  }
  for (const raw of ['![图](diary-art:../secret)', '记录 ![图](diary-art:river)']) {
    assert.deepEqual(diaryBlocks([raw]), [{ parts: [{ text: raw }] }])
  }
})

test('diary reading preserves single newlines and splits blank lines without parsing HTML', () => {
  const entry = readingEntry({ body: '一行\r\n下一行\r\n\r\n下一段\n \n<b>文字</b>' })
  assert.deepEqual(entry.paragraphs, ['一行\r\n下一行', '下一段', '<b>文字</b>'])
})

test('only diary media tokens render, with photos as blocks and stickers in the text', () => {
  const id = 'abcde123-1234-1234-1234-123456789abc'
  const photo = `![雨后](diary-photo:${id})`
  const sticker = `![](diary-sticker:${id})`
  const literal = '<b>原文</b> ![普通文字](https://example.org/a.jpg)'
  const source = `第一行\n😊${sticker}！\n\n${photo}\n\n${literal}`
  const { paragraphs } = readingEntry({ body: source })
  assert.deepEqual(diaryBlocks(paragraphs), [
    { parts: [{ text: '第一行\n😊' }, { type: 'sticker', id, caption: '' }, { text: '！' }] },
    { type: 'photo', id, caption: '雨后' },
    { parts: [{ text: literal }] },
  ])
  assert.deepEqual([...diaryImageIds(source)], [id])
})

test('legacy text precedes timed notes and same-minute notes keep API order', () => {
  const entry = readingEntry({ body: '旧正文', notes: [
    { time: '08:42', body: '早晨\n\n出门' }, { time: '08:42', body: '到站' },
  ] })
  assert.deepEqual(entry.paragraphs, ['旧正文'])
  assert.deepEqual(entry.notes, [
    { time: '08:42', paragraphs: ['早晨', '出门'] }, { time: '08:42', paragraphs: ['到站'] },
  ])
})

test('captions preserve brackets and backslashes across editing and preview', () => {
  const id = 'abcde123-1234-1234-1234-123456789abc'
  const caption = '山间 [小路] \\ 春'
  const reference = diaryMediaReference('photo', id, caption)
  assert.deepEqual(diaryBlocks([reference]), [{ type: 'photo', id, caption }])
  assert.deepEqual([...diaryImageIds(reference)], [id])
})

test('photo style query preserves backward compatibility and ignores unknown styles', () => {
  const id = 'abcde123-1234-1234-1234-123456789abc'
  assert.equal(diaryMediaReference('photo', id, '海边', 'tape'), `![海边](diary-photo:${id})`)
  const polaroid = diaryMediaReference('photo', id, '海边', 'polaroid')
  assert.equal(polaroid, `![海边](diary-photo:${id}?style=polaroid)`)
  assert.deepEqual(diaryBlocks([polaroid]), [{ type: 'photo', id, caption: '海边', style: 'polaroid' }])
  assert.deepEqual([...diaryImageIds(polaroid)], [id])
  const unknown = `![海边](diary-photo:${id}?style=mystery)`
  assert.deepEqual(diaryBlocks([unknown]), [{ type: 'photo', id, caption: '海边' }])
})
