package com.example.cookbook.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A cuisine, stored once and shared by every recipe that references it.
 *
 * The name is unique ignoring case, so "Italian" and "italian" can never become two rows. Writers
 * trim names before inserting.
 */
@Entity(tableName = "cuisines", indices = [Index(value = ["name"], unique = true)])
data class CuisineEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
  @ColumnInfo(name = "name", collate = ColumnInfo.NOCASE) val name: String,
)
