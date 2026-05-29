package com.example.traindesk.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface BaseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClients(clients: List<ClientEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Query("SELECT * FROM clients WHERE isDeleted = 0 ORDER BY lastName, firstName")
    suspend fun getAllClients(): List<ClientEntity>

    @Query("SELECT * FROM clients WHERE isDeleted = 0 AND userId = :userId ORDER BY lastName, firstName")
    suspend fun getClientsForUser(userId: String): List<ClientEntity>

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun getClientById(id: String): ClientEntity?

    @Query("SELECT * FROM clients WHERE pendingOperation != 'none'")
    suspend fun getPendingClients(): List<ClientEntity>

    @Query("DELETE FROM clients WHERE id = :id")
    suspend fun deleteClientById(id: String): Int

    @Query("DELETE FROM clients WHERE userId != :userId")
    suspend fun deleteClientsNotOwnedBy(userId: String): Int

    @Query("DELETE FROM clients WHERE userId = :userId AND pendingOperation = 'none'")
    suspend fun deleteSyncedClientsForUser(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkouts(workouts: List<WorkoutEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Query("SELECT * FROM workouts WHERE isDeleted = 0 ORDER BY dateTime ASC")
    suspend fun getAllWorkouts(): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE isDeleted = 0 AND userId = :userId ORDER BY dateTime ASC")
    suspend fun getWorkoutsForUser(userId: String): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getWorkoutById(id: String): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE pendingOperation != 'none'")
    suspend fun getPendingWorkouts(): List<WorkoutEntity>

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkoutById(id: String): Int

    @Query("DELETE FROM workouts WHERE userId != :userId")
    suspend fun deleteWorkoutsNotOwnedBy(userId: String): Int

    @Query("DELETE FROM workouts WHERE userId = :userId AND pendingOperation = 'none'")
    suspend fun deleteSyncedWorkoutsForUser(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackages(packages: List<WorkoutPackageEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(pkg: WorkoutPackageEntity): Long

    @Query("SELECT * FROM workout_packages WHERE clientId = :clientId AND isDeleted = 0 AND isActive = 1")
    suspend fun getActivePackages(clientId: String): List<WorkoutPackageEntity>

    @Query("SELECT * FROM workout_packages WHERE id = :id")
    suspend fun getPackageById(id: String): WorkoutPackageEntity?

    @Query("SELECT * FROM workout_packages WHERE pendingOperation != 'none'")
    suspend fun getPendingPackages(): List<WorkoutPackageEntity>

    @Query("DELETE FROM workout_packages WHERE id = :id")
    suspend fun deletePackageById(id: String): Int

    @Query("DELETE FROM workout_packages WHERE trainerId = :trainerId AND pendingOperation = 'none'")
    suspend fun deleteSyncedPackagesForTrainer(trainerId: String): Int

    @Query("DELETE FROM workout_packages WHERE clientId = :clientId AND pendingOperation = 'none'")
    suspend fun deleteSyncedPackagesForClient(clientId: String): Int

    @Query("DELETE FROM clients")
    suspend fun clearClients(): Int

    @Query("DELETE FROM workouts")
    suspend fun clearWorkouts(): Int

    @Query("DELETE FROM workout_packages")
    suspend fun clearPackages(): Int

    @Transaction
    suspend fun clearAllLocalData() {
        clearPackages()
        clearWorkouts()
        clearClients()
    }
}
