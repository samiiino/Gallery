package com.samiiino.gallery.library

import androidx.sqlite.db.SupportSQLiteProgram
import androidx.sqlite.db.SupportSQLiteQuery
import com.samiiino.gallery.library.db.LibraryDatabase

internal fun LibraryDatabase.plan(query: SupportSQLiteQuery): List<String> =
    openHelper.readableDatabase.query(object : SupportSQLiteQuery {
        override val sql = "EXPLAIN QUERY PLAN " + query.sql
        override val argCount = query.argCount
        override fun bindTo(statement: SupportSQLiteProgram) = query.bindTo(statement)
    }).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(3)) } }
