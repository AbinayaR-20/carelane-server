// Copy to carelane/src/lib/javaApi.js and add VITE_JAVA_API_URL=http://localhost:8080 to .env
import { supabase } from './supabase'

const BASE = import.meta.env.VITE_JAVA_API_URL || 'http://localhost:8080'

async function call(path) {
  const { data } = await supabase.auth.getSession()
  const token = data.session?.access_token
  if (!token) throw new Error('Not signed in')
  const res = await fetch(BASE + path, { headers: { Authorization: `Bearer ${token}` } })
  if (!res.ok) throw new Error(`Java API ${res.status}`)
  return res
}

// [{ visitId, priority, position, estimatedWaitMinutes }]
export const getWaitEstimates = async () => (await call('/api/predictions/queue')).json()

// Admin only: { totalVisits, avgWaitMinutes, avgConsultMinutes, byPriority, perDoctor, peakHours }
export const getSummary = async (days = 7) => (await call(`/api/analytics/summary?days=${days}`)).json()

// Admin only: downloads the CSV (a plain link can't send the token, so fetch it as a blob)
export async function downloadCsv(days = 7) {
  const blob = await (await call(`/api/analytics/export.csv?days=${days}`)).blob()
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = 'carelane-visits.csv'
  a.click()
  URL.revokeObjectURL(a.href)
}
