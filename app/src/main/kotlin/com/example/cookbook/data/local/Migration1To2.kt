package com.example.cookbook.data.local

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Replaces the stub v1 `recipes` table (`id`, `title`) with the real schema.
 *
 * Nothing ever wrote to the stub table, so it is dropped and not copied. The SQL is the `createSql`
 * of schema `2.json`, with the table name filled in, so Room's validation accepts the result.
 */
internal object Migration1To2 : Migration(1, 2) {
  override suspend fun migrate(connection: SQLiteConnection) {
    connection.execSQL("DROP TABLE IF EXISTS `recipes`")

    connection.execSQL(
      "CREATE TABLE IF NOT EXISTS `cuisines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
        "`name` TEXT NOT NULL COLLATE NOCASE)"
    )
    connection.execSQL(
      "CREATE UNIQUE INDEX IF NOT EXISTS `index_cuisines_name` ON `cuisines` (`name`)"
    )

    connection.execSQL(
      "CREATE TABLE IF NOT EXISTS `recipes` (" +
        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `remote_id` INTEGER, " +
        "`cuisine_id` INTEGER NOT NULL, `title` TEXT NOT NULL, `difficulty` TEXT NOT NULL, " +
        "`prep_minutes` INTEGER NOT NULL, `cook_minutes` INTEGER NOT NULL, " +
        "`servings` INTEGER NOT NULL, `image_url` TEXT NOT NULL, `rating` REAL NOT NULL, " +
        "`is_favourite` INTEGER NOT NULL DEFAULT 0, `created_by_user` INTEGER NOT NULL DEFAULT 0, " +
        "FOREIGN KEY(`cuisine_id`) REFERENCES `cuisines`(`id`) " +
        "ON UPDATE NO ACTION ON DELETE RESTRICT )"
    )
    connection.execSQL(
      "CREATE INDEX IF NOT EXISTS `index_recipes_cuisine_id` ON `recipes` (`cuisine_id`)"
    )
    connection.execSQL(
      "CREATE UNIQUE INDEX IF NOT EXISTS `index_recipes_remote_id` ON `recipes` (`remote_id`)"
    )

    connection.execSQL(
      "CREATE TABLE IF NOT EXISTS `recipe_ingredients` (" +
        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `recipe_id` INTEGER NOT NULL, " +
        "`position` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
        "FOREIGN KEY(`recipe_id`) REFERENCES `recipes`(`id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )"
    )
    connection.execSQL(
      "CREATE UNIQUE INDEX IF NOT EXISTS `index_recipe_ingredients_recipe_id_position` " +
        "ON `recipe_ingredients` (`recipe_id`, `position`)"
    )

    connection.execSQL(
      "CREATE TABLE IF NOT EXISTS `recipe_steps` (" +
        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `recipe_id` INTEGER NOT NULL, " +
        "`position` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
        "FOREIGN KEY(`recipe_id`) REFERENCES `recipes`(`id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )"
    )
    connection.execSQL(
      "CREATE UNIQUE INDEX IF NOT EXISTS `index_recipe_steps_recipe_id_position` " +
        "ON `recipe_steps` (`recipe_id`, `position`)"
    )
  }
}
