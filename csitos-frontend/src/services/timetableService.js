import { api } from './api'

export const timetableService = {
  list: (params) => api.get('/api/timetable', { params }).then((r) => r.data),
  labs: (params) => api.get('/api/timetable/labs', { params }).then((r) => r.data),
  mine: (params) => api.get('/api/timetable/mine', { params }).then((r) => r.data),
  myStudentTimetable: (params) => api.get('/api/timetable/students/me', { params }).then((r) => r.data),
  create: (data) => api.post('/api/timetable', data).then((r) => r.data),
  update: (id, data) => api.put(`/api/timetable/${id}`, data).then((r) => r.data),
  remove: (id) => api.delete(`/api/timetable/${id}`),
}
