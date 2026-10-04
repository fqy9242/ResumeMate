export class GenerationPendingError extends Error {
  constructor(taskId, message = '任务已提交，请到“我的简历”继续查看进度。') {
    super(message)
    this.name = 'GenerationPendingError'
    this.taskId = taskId
  }
}

export async function pollGenerationTask(taskId, {
  getTask,
  onUpdate = () => {},
  onTransientError = () => {},
  shouldContinue = () => true,
  timeoutMs = 20 * 60 * 1000,
  intervalMs = 1800,
  now = Date.now,
  sleep = (delay) => new Promise((resolve) => setTimeout(resolve, delay)),
}) {
  const deadline = now() + timeoutMs
  let failures = 0
  while (shouldContinue() && now() < deadline) {
    let task
    try {
      task = await getTask(taskId)
    } catch (error) {
      if (error.status && ![408, 429].includes(error.status) && error.status < 500) throw error
      failures += 1
      onTransientError(error)
      await sleep(Math.min(intervalMs * failures, 10_000))
      continue
    }
    if (!shouldContinue()) break
    failures = 0
    onUpdate(task)
    if (task?.status === 'COMPLETED') {
      if (!task.resumeId) throw new GenerationPendingError(taskId, '简历已完成，正在等待保存记录。请到“我的简历”查看。')
      return task
    }
    if (task?.status === 'FAILED') throw new Error(task.error || task.message || '后台简历生成失败。')
    await sleep(intervalMs)
  }
  throw new GenerationPendingError(taskId)
}
