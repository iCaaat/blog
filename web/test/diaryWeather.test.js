import assert from 'node:assert/strict'
import test from 'node:test'
import { defaultCity, describeCode, findCities, lookupWeather, presetCities } from '../src/features/diary/diaryWeather.js'

const signal = new AbortController().signal
const today = '2026-12-16'

test('weather only sends the selected city and date, and chooses forecast or archive', async t => {
  const calls = []
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push(url)
    assert.equal(options.credentials, 'omit')
    assert.equal(options.referrerPolicy, 'no-referrer')
    assert.equal(options.headers, undefined)
    const date = url.searchParams.get('start_date')
    assert.equal(url.searchParams.get('end_date'), date)
    return Response.json({
      daily: { time: [date], temperature_2m_min: [0], temperature_2m_max: [8], weather_code: [0] },
      current: { time: today + 'T08:15', temperature_2m: 3, weather_code: 0, relative_humidity_2m: 63, wind_speed_10m: 3 },
    })
  })
  const now = await lookupWeather(defaultCity, today, today, signal)
  assert.equal(now.snapshot.description, '晴')
  assert.equal(now.snapshot.lowTemp, 0)
  assert.equal(now.current.temperature_2m, 3)
  assert.equal(calls[0].hostname, 'api.open-meteo.com')
  assert.equal(calls[0].searchParams.has('current'), true)
  const past = await lookupWeather(defaultCity, '2026-12-02', today, signal)
  assert.equal(calls[1].hostname, 'archive-api.open-meteo.com')
  assert.equal(past.snapshot.source, 'archive')
  assert.equal(past.current, null)
  await lookupWeather(defaultCity, '2026-12-15', today, signal)
  assert.equal(calls[2].hostname, 'api.open-meteo.com')
  assert.equal(calls[2].searchParams.has('current'), false)
  await assert.rejects(lookupWeather(defaultCity, '1939-01-01', today, signal), RangeError)
  await assert.rejects(lookupWeather(defaultCity, '2027-01-01', today, signal), RangeError)
  assert.equal(calls.length, 3)
})

test('missing data, wrong dates and API errors never produce a snapshot', async t => {
  const replies = [
    Response.json({ daily: { time: [today], temperature_2m_min: [null], temperature_2m_max: [9], weather_code: [1] } }),
    Response.json({ daily: { time: ['2026-12-15'], temperature_2m_min: [0], temperature_2m_max: [7], weather_code: [1] } }),
    new Response(null, { status: 429 }),
  ]
  t.mock.method(globalThis, 'fetch', async () => replies.shift())
  for (let i = 0; i < 3; i++) await assert.rejects(lookupWeather(defaultCity, today, today, signal))
})

test('Chinese geocoding keeps location names and distinguishes same-name cities', async t => {
  t.mock.method(globalThis, 'fetch', async url => {
    assert.equal(url.searchParams.get('name'), '深圳')
    assert.equal(url.searchParams.get('language'), 'zh')
    return Response.json({ results: [{ name: '深圳', country: '中国', admin1: '广东省', latitude: 22.54, longitude: 114.06 }] })
  })
  assert.deepEqual(await findCities('深圳', signal),
    [{ city: '深圳', region: '广东省 · 中国', latitude: 22.54, longitude: 114.06 }])
  assert.equal(describeCode(63), '中雨')
  assert.equal(describeCode(95), '雷雨')
})

test('preset cities include the configured hometown and frequent stops', () => {
  assert.deepEqual(presetCities.map(item => item.city), ['长沙', '深圳', '衡阳', '娄底', '醴陵'])
  for (const city of presetCities) {
    assert.ok(Number.isFinite(city.latitude) && Number.isFinite(city.longitude))
  }
})
