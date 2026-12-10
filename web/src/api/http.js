const API_BASE = (import.meta.env?.VITE_API_BASE_URL ?? '/api').replace(/\/$/, '')

export const apiUrl = (path) => `${API_BASE}${path}`

export class ApiError extends Error {
  constructor(status, message = '') {
    super(message || `请求失败（${status}）`)
    this.name = 'ApiError'
    this.status = status
  }
}

export async function request(path, { onUploadProgress, responseType, ...options } = {}) {
  const requestOptions = {
    ...options,
    headers: {
      Accept: responseType === 'blob' ? '*/*' : 'application/json',
      ...options.headers,
    },
  }
  const response = await (onUploadProgress
    ? upload(apiUrl(path), requestOptions, onUploadProgress)
    : fetch(apiUrl(path), requestOptions))
  if (!response.ok) {
    let message = ''
    try {
      const data = await response.json()
      message = data.detail ?? data.message ?? ''
    } catch {}
    throw new ApiError(response.status, message)
  }
  if (response.status === 204) return null
  if (responseType === 'blob') return response.blob()
  return response.json()
}

function upload(url, { method = 'POST', headers, body }, onProgress) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.upload.onprogress = ({ lengthComputable, loaded, total }) => {
      onProgress(lengthComputable && total ? Math.floor(100 * loaded / total) : null)
    }
    xhr.open(method, url)
    for (const [name, value] of Object.entries(headers)) xhr.setRequestHeader(name, value)
    xhr.onload = () => resolve(new Response(xhr.responseText || null, { status: xhr.status }))
    xhr.onerror = () => reject(new ApiError(0, '上传连接中断，请检查网络后重试'))
    xhr.onabort = () => reject(new DOMException('上传已中止', 'AbortError'))
    xhr.send(body)
  })
}
