export function adminDestination(router, requested) {
  return typeof requested === 'string' && requested.startsWith('/')
    && !requested.startsWith('//') && router.resolve(requested).meta.requiresAdmin
    ? requested : { name: 'admin-posts' }
}
