package com.example.android.notepad;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.test.AndroidTestCase;

/** Upgrade preserves every retained field, including archived notes, and removes password data. */
public class NotePadRemoveLockTest extends AndroidTestCase {
    public void testV6UpgradePreservesAllNoteFieldsFoldersAndIds() {
        SQLiteDatabase db=SQLiteDatabase.create(null);
        NotePadProvider.DatabaseHelper helper=new NotePadProvider.DatabaseHelper(getContext());
        try {
            db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER,"
                    + "pinned INTEGER,background INTEGER,category_id INTEGER,deleted_at INTEGER,importance INTEGER,"
                    + "paper_style INTEGER,paper_texture INTEGER,paper_margin INTEGER,lock_hash TEXT,lock_salt TEXT)");
            db.execSQL("CREATE TABLE categories (_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE)");
            db.execSQL("INSERT INTO categories VALUES(8,'学习')");
            db.execSQL("INSERT INTO notes VALUES(17,'旧加锁标题','中文正文😀',123,456,1,4,8,0,2,5,3,4,'旧哈希','旧盐')");
            db.execSQL("INSERT INTO notes VALUES(31,'最近删除','保留内容',555,666,0,2,8,123456,1,3,1,2,'另一哈希','另一盐')");
            helper.onUpgrade(db,6,7);
            Cursor c=db.rawQuery("SELECT * FROM notes ORDER BY _id",null);
            try {
                assertEquals(2,c.getCount());assertEquals(-1,c.getColumnIndex("lock_hash"));assertEquals(-1,c.getColumnIndex("lock_salt"));
                assertTrue(c.moveToFirst());assertEquals(17,c.getLong(0));assertEquals("旧加锁标题",c.getString(1));assertEquals("中文正文😀",c.getString(2));
                long[] expected={123,456,1,4,8,0,2,5,3,4};for(int i=0;i<expected.length;i++)assertEquals(expected[i],c.getLong(i+3));
                assertTrue(c.moveToNext());assertEquals(31,c.getLong(0));assertEquals("保留内容",c.getString(2));assertEquals(123456,c.getLong(c.getColumnIndexOrThrow("deleted_at")));
            } finally {c.close();}
            c=db.rawQuery("SELECT name FROM categories WHERE _id=8",null);try{assertTrue(c.moveToFirst());assertEquals("学习",c.getString(0));}finally{c.close();}
            c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='index' AND name='notes_scope'",null);try{assertTrue(c.moveToFirst());}finally{c.close();}
            db.execSQL("INSERT INTO notes(title,note) VALUES('新笔记','新正文')");
            c=db.rawQuery("SELECT _id FROM notes WHERE title='新笔记'",null);try{assertTrue(c.moveToFirst());assertTrue(c.getLong(0)>31);}finally{c.close();}
        } finally {db.close();helper.close();}
    }
    public void testLegacyV2UpgradeAndFreshInstallHaveNoPasswordColumns() {
        NotePadProvider.DatabaseHelper helper=new NotePadProvider.DatabaseHelper(getContext());
        SQLiteDatabase old=SQLiteDatabase.create(null),fresh=SQLiteDatabase.create(null);
        try {
            old.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER)");
            old.execSQL("INSERT INTO notes VALUES(91,'旧版','旧版正文',123,456)");helper.onUpgrade(old,2,7);
            Cursor c=old.rawQuery("SELECT * FROM notes",null);try{
                assertTrue(c.moveToFirst());assertEquals(91,c.getLong(0));assertEquals("旧版正文",c.getString(2));assertEquals(456,c.getLong(c.getColumnIndexOrThrow("modified")));
                assertEquals(0,c.getInt(c.getColumnIndexOrThrow("importance")));assertEquals(1,c.getInt(c.getColumnIndexOrThrow("paper_margin")));
                assertEquals(-1,c.getColumnIndex("lock_hash"));
            }finally{c.close();}
            helper.onCreate(fresh);c=fresh.rawQuery("SELECT * FROM notes",null);
            try{assertEquals(13,c.getColumnCount());assertEquals(-1,c.getColumnIndex("lock_hash"));assertEquals(-1,c.getColumnIndex("lock_salt"));}finally{c.close();}
        }finally{old.close();fresh.close();helper.close();}
    }
}
