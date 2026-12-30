import assert from 'node:assert/strict'
import test from 'node:test'
import {
  centsToAmountInput,
  filterAndSortWatchlist,
  formatPlaytimeHours,
  formatPriceCents,
  parseAmountToCents,
  parseSteamAppInput,
} from '../src/features/steam/steamUtils.js'

test('parseSteamAppInput handles digits, store URLs, steam URIs, and keywords', () => {
  assert.deepEqual(parseSteamAppInput('1245620'), { type: 'appId', query: '1245620', appId: 1245620 })
  assert.deepEqual(
    parseSteamAppInput('https://store.steampowered.com/app/1091500/Cyberpunk_2077/'),
    { type: 'appId', query: 'https://store.steampowered.com/app/1091500/Cyberpunk_2077/', appId: 1091500 },
  )
  assert.deepEqual(parseSteamAppInput('steam://store/570'), { type: 'appId', query: 'steam://store/570', appId: 570 })
  assert.deepEqual(parseSteamAppInput('艾尔登法环'), { type: 'keyword', query: '艾尔登法环', appId: null })
  assert.deepEqual(parseSteamAppInput('   '), { type: 'empty', query: '', appId: null })
})

test('formatPriceCents and amount conversions format minor currency units cleanly', () => {
  assert.equal(formatPriceCents(19900, 'CNY'), '¥199.00')
  assert.equal(formatPriceCents(2999, 'USD'), '$29.99')
  assert.equal(formatPriceCents(880000, 'JPY'), '¥8800')
  assert.equal(formatPriceCents(null, 'CNY'), '')

  assert.equal(parseAmountToCents('149'), 14900)
  assert.equal(parseAmountToCents('99.5'), 9950)
  assert.equal(parseAmountToCents(''), null)
  assert.ok(Number.isNaN(parseAmountToCents('-10')))
  assert.ok(Number.isNaN(parseAmountToCents('12.345')))

  assert.equal(centsToAmountInput(14900), '149')
  assert.equal(centsToAmountInput(9950), '99.50')
  assert.equal(centsToAmountInput(null), '')
})

test('formatPlaytimeHours formats minutes and hours', () => {
  assert.equal(formatPlaytimeHours(0), '0 小时')
  assert.equal(formatPlaytimeHours(45), '45 分钟')
  assert.equal(formatPlaytimeHours(150), '2.5 小时')
  assert.equal(formatPlaytimeHours(7200), '120 小时')
})

test('filterAndSortWatchlist filters by discount/target/unowned/keyword and sorts accurately', () => {
  const items = [
    { appId: 1, name: 'Alpha', note: '联机', discountPercent: 0, finalCents: 19800, targetReached: false, owned: false, createdAt: '2026-12-01T00:00:00Z' },
    { appId: 2, name: 'Beta', note: '史低冲', discountPercent: 50, finalCents: 9900, targetReached: true, owned: false, createdAt: '2026-12-03T00:00:00Z' },
    { appId: 3, name: 'Gamma', note: '', discountPercent: 20, finalCents: 12000, targetReached: false, owned: true, createdAt: '2026-12-02T00:00:00Z' },
  ]

  assert.deepEqual(filterAndSortWatchlist(items, { filter: 'discount' }).map(i => i.appId), [2, 3])
  assert.deepEqual(filterAndSortWatchlist(items, { filter: 'target' }).map(i => i.appId), [2])
  assert.deepEqual(filterAndSortWatchlist(items, { filter: 'unowned' }).map(i => i.appId), [2, 1])
  assert.deepEqual(filterAndSortWatchlist(items, { keyword: '史低' }).map(i => i.appId), [2])
  assert.deepEqual(filterAndSortWatchlist(items, { sort: 'discount' }).map(i => i.appId), [2, 3, 1])
  assert.deepEqual(filterAndSortWatchlist(items, { sort: 'price-asc' }).map(i => i.appId), [2, 3, 1])
  assert.deepEqual(filterAndSortWatchlist(items, { sort: 'price-desc' }).map(i => i.appId), [1, 3, 2])
})
