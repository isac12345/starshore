//! Jembatan JNI untuk kelas Kotlin `app.starshore.RustVideoList`.
//!
//! Aturan:
//! - Satu panggilan JNI per operasi (data dikirim sebagai array, bukan per elemen).
//! - Setiap fungsi dibungkus catch_unwind; kegagalan apa pun mengembalikan null dan Kotlin memakai jalur lama.
//! - Local reference dihapus per elemen: ART hanya mengizinkan sekitar 512 local ref sekaligus.
//! - Rust tidak menyentuh file; hanya menghitung.

use crate::video_list::{chips, search, Entry, Sort};
use jni::objects::{JClass, JLongArray, JObject, JObjectArray, JString};
use jni::sys::{jboolean, jint, jintArray, jobjectArray};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

/// Versi antarmuka. Kotlin memeriksa nilai ini setelah memuat library; beda = jangan dipakai.
pub const ABI_VERSION: jint = 1;

fn guard<T>(f: impl FnOnce() -> Option<T>) -> Option<T> {
    catch_unwind(AssertUnwindSafe(f)).ok().flatten()
}

fn strings(env: &mut JNIEnv, arr: &JObjectArray) -> Option<Vec<String>> {
    let n = env.get_array_length(arr).ok()?;
    if n < 0 {
        return None;
    }
    let mut out = Vec::with_capacity(n as usize);
    for i in 0..n {
        let obj = env.get_object_array_element(arr, i).ok()?;
        let js = JString::from(obj);
        let s: String = env.get_string(&js).ok()?.into();
        let _ = env.delete_local_ref(js);
        out.push(s);
    }
    Some(out)
}

fn longs(env: &mut JNIEnv, arr: &JLongArray) -> Option<Vec<i64>> {
    let n = env.get_array_length(arr).ok()?;
    if n < 0 {
        return None;
    }
    let mut v = vec![0i64; n as usize];
    env.get_long_array_region(arr, 0, &mut v).ok()?;
    Some(v)
}

#[no_mangle]
pub extern "system" fn Java_app_starshore_RustVideoList_nativeVersion(_env: JNIEnv, _c: JClass) -> jint {
    ABI_VERSION
}

/// Cari lalu urutkan. Mengembalikan IntArray indeks entri, atau null bila gagal.
#[no_mangle]
pub extern "system" fn Java_app_starshore_RustVideoList_nativeSearch(
    mut env: JNIEnv,
    _c: JClass,
    hay: JObjectArray,
    keys: JObjectArray,
    folders: JObjectArray,
    sizes: JLongArray,
    modified: JLongArray,
    tokens: JObjectArray,
    has_folder: jboolean,
    folder: JString,
    sort: jint,
) -> jintArray {
    guard(|| {
        let hay = strings(&mut env, &hay)?;
        let keys = strings(&mut env, &keys)?;
        let folders = strings(&mut env, &folders)?;
        let sizes = longs(&mut env, &sizes)?;
        let modified = longs(&mut env, &modified)?;
        let tokens = strings(&mut env, &tokens)?;
        let n = hay.len();
        if keys.len() != n || folders.len() != n || sizes.len() != n || modified.len() != n {
            return None;
        }
        let entries: Vec<Entry> = hay
            .into_iter()
            .zip(keys)
            .zip(folders)
            .zip(sizes.into_iter().zip(modified))
            .map(|(((hay, key), folder), (size, modified))| Entry { hay, key, folder, size, modified })
            .collect();
        let folder_filter: Option<String> = if has_folder != 0 {
            Some(env.get_string(&folder).ok()?.into())
        } else {
            None
        };
        let sort = Sort::from_code(sort)?;
        let idx = search(&entries, &tokens, folder_filter.as_deref(), sort);
        let data: Vec<jint> = idx.iter().map(|&i| i as jint).collect();
        let out = env.new_int_array(data.len() as jint).ok()?;
        env.set_int_array_region(&out, 0, &data).ok()?;
        Some(out.into_raw())
    })
    .unwrap_or(std::ptr::null_mut())
}

/// Chip folder. Mengembalikan String[] berpasangan: folder, jumlah, folder, jumlah, ...
#[no_mangle]
pub extern "system" fn Java_app_starshore_RustVideoList_nativeChips(
    mut env: JNIEnv,
    _c: JClass,
    folders: JObjectArray,
) -> jobjectArray {
    guard(|| {
        let folders = strings(&mut env, &folders)?;
        let list = chips(&folders);
        let arr = env
            .new_object_array((list.len() * 2) as jint, "java/lang/String", JObject::null())
            .ok()?;
        for (i, (folder, count)) in list.iter().enumerate() {
            let f = env.new_string(folder).ok()?;
            env.set_object_array_element(&arr, (i * 2) as jint, &f).ok()?;
            let _ = env.delete_local_ref(f);
            let c = env.new_string(count.to_string()).ok()?;
            env.set_object_array_element(&arr, (i * 2 + 1) as jint, &c).ok()?;
            let _ = env.delete_local_ref(c);
        }
        Some(arr.into_raw())
    })
    .unwrap_or(std::ptr::null_mut())
}
