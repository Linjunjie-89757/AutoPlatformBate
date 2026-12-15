export function createApiCaseMutationGuard() {
  const activeKeys = new Set<string>()

  return async function run<T>(key: string, action: () => Promise<T>): Promise<T | undefined> {
    if (activeKeys.has(key)) return undefined
    activeKeys.add(key)

    try {
      return await action()
    } finally {
      activeKeys.delete(key)
    }
  }
}
