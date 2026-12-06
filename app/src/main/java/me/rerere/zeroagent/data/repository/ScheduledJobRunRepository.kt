package me.rerere.zeroagent.data.repository

import me.rerere.zeroagent.data.db.dao.ScheduledJobRunDao
import me.rerere.zeroagent.data.db.entity.ScheduledJobRunEntity

class ScheduledJobRunRepository(private val dao: ScheduledJobRunDao) {
    fun observeStartTimes(assistantId: String?, sinceMs: Long, untilMs: Long) =
        dao.observeStartTimes(assistantId, sinceMs, untilMs)

    suspend fun getRecent(jobId: String, limit: Int) = dao.getRecent(jobId, limit)
    suspend fun getStranded(stalenessMs: Long) = dao.getStranded(stalenessMs)
    suspend fun insert(row: ScheduledJobRunEntity) = dao.insert(row)
    suspend fun update(row: ScheduledJobRunEntity) = dao.update(row)
    suspend fun trim(jobId: String, keep: Int) = dao.trim(jobId, keep)
    suspend fun deleteAllForJob(jobId: String) = dao.deleteAllForJob(jobId)
    suspend fun getMostRecent(jobId: String) = dao.getMostRecent(jobId)
    suspend fun countSuccessful(jobId: String) = dao.countSuccessful(jobId)
}
