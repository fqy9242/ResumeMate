import assert from 'node:assert/strict'
import { test } from 'node:test'
import { applyOptimizationSuggestion, createWordBlob } from '../src/resumeWorkflow.js'

const resume = () => ({
  name: 'Demo student',
  summary: 'Built backend APIs for a course project.',
  skills: ['Python', 'MySQL'],
  projects: [
    { name: 'First project', bullets: ['Built the course API.'] },
    { name: 'Second project', bullets: ['Tested concurrent enrollment.'] },
  ],
  work: [{ company: 'Internship company', bullets: ['Implemented reporting.'] }],
})

test('A project suggestion replaces its original in the correct project', () => {
  const original = resume()
  const result = applyOptimizationSuggestion(original, {
    tag: 'Project evidence', original: 'Tested concurrent enrollment.', optimized: 'Verified enrollment transaction boundaries.',
  })
  assert.deepEqual(result.projects[0], original.projects[0])
  assert.deepEqual(result.projects[1].bullets, ['Verified enrollment transaction boundaries.'])
  assert.equal(original.projects[1].bullets[0], 'Tested concurrent enrollment.')
})

test('Summary and skill suggestions update their own fields', () => {
  const original = resume()
  const summary = applyOptimizationSuggestion(original, {
    tag: 'Summary', original: original.summary, optimized: 'Developed and tested backend APIs in a course project.',
  })
  assert.equal(summary.summary, 'Developed and tested backend APIs in a course project.')
  assert.deepEqual(summary.projects, original.projects)

  const skill = applyOptimizationSuggestion(original, {
    tag: 'Skills', original: 'Python', optimized: 'Used Python for backend scripting.',
  })
  assert.deepEqual(skill.skills, ['Used Python for backend scripting.', 'MySQL'])
  assert.deepEqual(skill.projects, original.projects)
})

test('Work experience is rewritten without modifying project experience', () => {
  const original = resume()
  const result = applyOptimizationSuggestion(original, {
    original: 'Implemented reporting.', optimized: 'Implemented and verified reporting endpoints.',
  })
  assert.deepEqual(result.work[0].bullets, ['Implemented and verified reporting endpoints.'])
  assert.deepEqual(result.projects, original.projects)
})

test('Unmatched and ambiguous advice is not pasted into an unrelated field', () => {
  const original = resume()
  assert.equal(applyOptimizationSuggestion(original, { original: 'Missing metric', optimized: 'Please add real metrics.' }), original)
  original.projects[1].bullets = [...original.projects[0].bullets]
  assert.equal(applyOptimizationSuggestion(original, { original: 'Built the course API.', optimized: 'Ambiguous rewrite.' }), original)
})

test('Instruction-only fallback advice never overwrites resume content', () => {
  const original = resume()
  assert.equal(applyOptimizationSuggestion(original, {
    original: original.summary, optimized: 'Please add more project evidence.', autoApplicable: false,
  }), original)
})

test('Word export includes both work and projects when both exist', async () => {
  const html = await createWordBlob(resume()).text()
  assert.ok(html.includes('Internship company'))
  assert.ok(html.includes('First project'))
  assert.ok(html.includes('Second project'))
})
