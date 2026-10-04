import assert from 'node:assert/strict'
import { test } from 'node:test'
import { GenerationPendingError, pollGenerationTask } from '../src/generationTasks.js'

function clock() {
  let time = 0
  return { now: () => time, sleep: async (delay) => { time += delay } }
}

test('Temporary network and server errors are retried without creating another task', async () => {
  const states = [new TypeError('Network unavailable'), Object.assign(new Error('Unavailable'), { status: 503 }),
    { status: 'PROCESSING', progress: 70 }, { status: 'COMPLETED', resumeId: 'resume-1' }]
  const requested = []
  const updates = []
  let retries = 0
  const result = await pollGenerationTask('task-1', {
    ...clock(),
    getTask: async (id) => {
      requested.push(id)
      const state = states.shift()
      if (state instanceof Error) throw state
      return state
    },
    onUpdate: (task) => updates.push(task.progress),
    onTransientError: () => retries++,
  })
  assert.equal(result.resumeId, 'resume-1')
  assert.equal(retries, 2)
  assert.deepEqual(requested, Array(4).fill('task-1'))
  assert.equal(updates[0], 70)
})

test('Unauthorized status is not hidden by retrying', async () => {
  const denied = Object.assign(new Error('Session expired'), { status: 401 })
  await assert.rejects(pollGenerationTask('task-1', { ...clock(), getTask: async () => { throw denied } }), (error) => error === denied)
})

test('A polling deadline means unknown progress, not a failed background generation', async () => {
  await assert.rejects(pollGenerationTask('task-1', {
    ...clock(), timeoutMs: 3000, getTask: async () => ({ status: 'PROCESSING' }),
  }), (error) => error instanceof GenerationPendingError && error.taskId === 'task-1')
})

test('Leaving the page stops polling and completion callbacks', async () => {
  let mounted = true
  let updated = false
  await assert.rejects(pollGenerationTask('task-1', {
    ...clock(), shouldContinue: () => mounted,
    getTask: async () => { mounted = false; return { status: 'COMPLETED', resumeId: 'resume-1' } },
    onUpdate: () => { updated = true },
  }), GenerationPendingError)
  assert.equal(updated, false)
})

test('A failed background task exposes its actual failure reason', async () => {
  await assert.rejects(pollGenerationTask('task-1', {
    ...clock(), getTask: async () => ({ status: 'FAILED', error: 'Model connection failed' }),
  }), /Model connection failed/)
})
