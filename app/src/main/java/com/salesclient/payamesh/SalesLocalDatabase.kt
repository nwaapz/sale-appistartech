package com.salesclient.payamesh

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/** Private, queryable copy of server records. JSON preserves fields added by the backend. */
class SalesLocalDatabase(context: Context) : SQLiteOpenHelper(context, "sales_data.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records (collection TEXT NOT NULL, record_id TEXT NOT NULL, name TEXT, payload TEXT NOT NULL, PRIMARY KEY(collection, record_id))")
        db.execSQL("CREATE INDEX records_name ON records(collection, name)")
        db.execSQL("CREATE TABLE responses (collection TEXT PRIMARY KEY, payload TEXT NOT NULL, fetched_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE images (url TEXT PRIMARY KEY, local_name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE cart_items (product_id TEXT PRIMARY KEY, quantity INTEGER NOT NULL DEFAULT 1, updated_at INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("CREATE TABLE IF NOT EXISTS cart_items (product_id TEXT PRIMARY KEY, quantity INTEGER NOT NULL DEFAULT 1, updated_at INTEGER NOT NULL)")
    }

    fun isComplete(userId: Int): Boolean = readableDatabase.rawQuery(
        "SELECT value FROM metadata WHERE key = 'complete_user_id'", null,
    ).use { cursor -> cursor.moveToFirst() && cursor.getString(0) == userId.toString() }

    fun saveCollection(collection: String, response: JSONObject, arrayKey: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("records", "collection = ?", arrayOf(collection))
            val records = response.optJSONArray(arrayKey) ?: JSONArray()
            for (index in 0 until records.length()) {
                val item = records.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: "index_$index"
                val values = ContentValues().apply {
                    put("collection", collection)
                    put("record_id", id)
                    put("name", item.optString("name").ifBlank { item.optString("title") })
                    put("payload", item.toString())
                }
                db.insertWithOnConflict("records", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.insertWithOnConflict("responses", null, ContentValues().apply {
                put("collection", collection)
                put("payload", response.toString())
                put("fetched_at", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun mergeCollection(collection: String, response: JSONObject, arrayKey: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val records = response.optJSONArray(arrayKey) ?: JSONArray()
            for (index in 0 until records.length()) {
                val item = records.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                db.insertWithOnConflict("records", null, ContentValues().apply {
                    put("collection", collection)
                    put("record_id", id)
                    put("name", item.optString("name").ifBlank { item.optString("title") })
                    put("payload", item.toString())
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveImage(url: String, localName: String) {
        writableDatabase.insertWithOnConflict("images", null, ContentValues().apply {
            put("url", url)
            put("local_name", localName)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun markComplete(userId: Int) {
        writableDatabase.insertWithOnConflict("metadata", null, ContentValues().apply {
            put("key", "complete_user_id")
            put("value", userId.toString())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun clearAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            listOf("records", "responses", "images", "metadata", "cart_items").forEach { db.delete(it, null, null) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun records(collection: String): List<JSONObject> {
        val result = mutableListOf<JSONObject>()
        readableDatabase.rawQuery(
            "SELECT payload FROM records WHERE collection = ? ORDER BY name", arrayOf(collection),
        ).use { cursor -> while (cursor.moveToNext()) result += JSONObject(cursor.getString(0)) }
        return result
    }

    fun response(collection: String): JSONObject? = readableDatabase.rawQuery(
        "SELECT payload FROM responses WHERE collection = ?", arrayOf(collection),
    ).use { cursor -> if (cursor.moveToFirst()) JSONObject(cursor.getString(0)) else null }

    fun imageFileName(url: String): String? = readableDatabase.rawQuery(
        "SELECT local_name FROM images WHERE url = ?", arrayOf(url),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    fun cartTotalQuantity(): Int = readableDatabase.rawQuery("SELECT COALESCE(SUM(quantity), 0) FROM cart_items", null).use { cursor ->
        if (cursor.moveToFirst()) cursor.getInt(0) else 0
    }

    fun cartItems(): List<Pair<JSONObject?, Int>> {
        val result = mutableListOf<Pair<JSONObject?, Int>>()
        readableDatabase.rawQuery(
            """
                SELECT COALESCE(p.payload, s.payload), c.quantity, c.product_id
                FROM cart_items c
                LEFT JOIN records p
                  ON p.collection = 'products'
                 AND p.record_id = c.product_id
                 AND CAST(c.product_id AS INTEGER) > 0
                LEFT JOIN records s
                  ON s.collection = 'product_series'
                 AND s.record_id = CAST(ABS(CAST(c.product_id AS INTEGER)) AS TEXT)
                 AND CAST(c.product_id AS INTEGER) < 0
                ORDER BY c.updated_at DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val cartId = cursor.getString(2)
                val payload = cursor.getString(0)?.let { json ->
                    JSONObject(json).put("id", cartId.toIntOrNull() ?: cartId)
                } ?: JSONObject().put("id", cartId).put("name", "محصول موجود نیست")
                result += payload to cursor.getInt(1)
            }
        }
        return result
    }

    fun clearCart() {
        writableDatabase.delete("cart_items", null, null)
    }

    fun cartQuantity(productId: String): Int = readableDatabase.rawQuery(
        "SELECT quantity FROM cart_items WHERE product_id = ?", arrayOf(productId),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    fun setCartQuantity(productId: String, quantity: Int) {
        if (quantity <= 0) {
            removeFromCart(productId)
            return
        }
        writableDatabase.insertWithOnConflict("cart_items", null, ContentValues().apply {
            put("product_id", productId)
            put("quantity", quantity)
            put("updated_at", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun addToCart(productId: String) {
        setCartQuantity(productId, cartQuantity(productId) + 1)
    }

    fun removeFromCart(productId: String) {
        writableDatabase.delete("cart_items", "product_id = ?", arrayOf(productId))
    }
}
