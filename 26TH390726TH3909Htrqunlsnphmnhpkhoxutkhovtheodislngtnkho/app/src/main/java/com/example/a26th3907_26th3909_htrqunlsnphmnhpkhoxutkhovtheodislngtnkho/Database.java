package com.example.a26th3907_26th3909_htrqunlsnphmnhpkhoxutkhovtheodislngtnkho;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class Database extends SQLiteOpenHelper {

    private static final String DB_NAME = "warehouse.db";
    private static final int DB_VERSION = 2;

    public static class Product {
        public int id;
        public String name;
        public String unit;
        public double price;
        public int stockQty;
        public int minStock;

        public Product(int id, String name, String unit, double price, int stockQty, int minStock) {
            this.id = id;
            this.name = name;
            this.unit = unit;
            this.price = price;
            this.stockQty = stockQty;
            this.minStock = minStock;
        }

        @Override
        public String toString() {
            String warn = (stockQty <= minStock) ? "  [SẮP HẾT]" : "";
            return name + "\nTồn: " + stockQty + " " + unit + "  •  Giá: " + String.format(Locale.US, "%,.0f", price) + "đ" + warn;
        }
    }

    public Database(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE products (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT UNIQUE NOT NULL," +
                "unit TEXT NOT NULL," +
                "price REAL DEFAULT 0," +
                "stock_qty INTEGER DEFAULT 0," +
                "min_stock INTEGER DEFAULT 5)");

        db.execSQL("CREATE TABLE transactions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "product_id INTEGER NOT NULL," +
                "type TEXT NOT NULL," +
                "quantity INTEGER NOT NULL," +
                "note TEXT," +
                "created_at TEXT NOT NULL)");

        seedProduct(db, "Khăn khô Minh Hưng 900g", "Gói", 65000, 20, 5);
        seedProduct(db, "Khăn khô Minh Hưng 600g", "Gói", 48000, 25, 8);
        seedProduct(db, "Khăn khô Minh Hưng 300g", "Gói", 28000, 30, 10);
        seedProduct(db, "Khăn rút Minh Hưng 1000g", "Gói", 72000, 15, 5);
        seedProduct(db, "Khăn rút Minh Hưng 800g", "Gói", 58000, 4, 5);
        seedProduct(db, "Khăn mặt cuộn Minh Hưng", "Cuộn", 35000, 18, 6);
    }

    private void seedProduct(SQLiteDatabase db, String name, String unit, double price, int stock, int minStock) {
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("unit", unit);
        cv.put("price", price);
        cv.put("stock_qty", stock);
        cv.put("min_stock", minStock);
        db.insert("products", null, cv);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS transactions");
        db.execSQL("DROP TABLE IF EXISTS products");
        onCreate(db);
    }

    public List<Product> getAllProducts(String keyword) {
        List<Product> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c;
        if (keyword == null || keyword.trim().isEmpty()) {
            c = db.rawQuery("SELECT * FROM products ORDER BY id ASC", null);
        } else {
            String k = "%" + keyword.trim() + "%";
            c = db.rawQuery("SELECT * FROM products WHERE name LIKE ? ORDER BY id ASC", new String[]{k});
        }
        while (c.moveToNext()) {
            list.add(new Product(
                    c.getInt(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("name")),
                    c.getString(c.getColumnIndexOrThrow("unit")),
                    c.getDouble(c.getColumnIndexOrThrow("price")),
                    c.getInt(c.getColumnIndexOrThrow("stock_qty")),
                    c.getInt(c.getColumnIndexOrThrow("min_stock"))
            ));
        }
        c.close();
        return list;
    }

    public boolean insertProduct(String name, String unit, double price, int stockQty, int minStock) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("unit", unit);
        cv.put("price", price);
        cv.put("stock_qty", stockQty);
        cv.put("min_stock", minStock);
        return db.insert("products", null, cv) != -1;
    }

    public boolean updateProduct(int id, String name, String unit, double price, int minStock) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("unit", unit);
        cv.put("price", price);
        cv.put("min_stock", minStock);
        return db.update("products", cv, "id = ?", new String[]{String.valueOf(id)}) > 0;
    }

    public void deleteProduct(int id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("transactions", "product_id = ?", new String[]{String.valueOf(id)});
        db.delete("products", "id = ?", new String[]{String.valueOf(id)});
    }

    public String performTransaction(int productId, String type, int qty, String note) {
        if (qty <= 0) return "Số lượng phải lớn hơn 0.";
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor c = db.rawQuery("SELECT stock_qty, unit FROM products WHERE id = ?", new String[]{String.valueOf(productId)});
            if (!c.moveToFirst()) {
                c.close();
                return "Không tìm thấy sản phẩm.";
            }
            int currentStock = c.getInt(0);
            String unit = c.getString(1);
            c.close();

            int newStock;
            if ("IN".equals(type)) {
                newStock = currentStock + qty;
            } else {
                if (currentStock < qty) {
                    return "Tồn kho không đủ! Hiện còn " + currentStock + " " + unit;
                }
                newStock = currentStock - qty;
            }

            ContentValues updateCv = new ContentValues();
            updateCv.put("stock_qty", newStock);
            db.update("products", updateCv, "id = ?", new String[]{String.valueOf(productId)});

            String now = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());
            ContentValues transCv = new ContentValues();
            transCv.put("product_id", productId);
            transCv.put("type", type);
            transCv.put("quantity", qty);
            transCv.put("note", note == null ? "" : note);
            transCv.put("created_at", now);
            db.insert("transactions", null, transCv);

            db.setTransactionSuccessful();
            return null;
        } finally {
            db.endTransaction();
        }
    }

    public List<String> getRecentTransactions() {
        List<String> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT t.type, t.quantity, t.note, t.created_at, p.name, p.unit " +
                        "FROM transactions t INNER JOIN products p ON t.product_id = p.id " +
                        "ORDER BY t.id DESC", null);
        while (c.moveToNext()) {
            String sign = "IN".equals(c.getString(0)) ? "+ " : "- ";
            int qty = c.getInt(1);
            String note = c.getString(2);
            String time = c.getString(3);
            String name = c.getString(4);
            String unit = c.getString(5);
            String line = sign + qty + " " + unit + " • " + name + "\n" + time + (note.isEmpty() ? "" : " • " + note);
            list.add(line);
        }
        c.close();
        return list;
    }

    public int getTotalProductCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM products", null);
        int count = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return count;
    }

    public int getTotalStock() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COALESCE(SUM(stock_qty), 0) FROM products", null);
        int total = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return total;
    }

    public int getLowStockCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM products WHERE stock_qty <= min_stock", null);
        int count = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return count;
    }
}
