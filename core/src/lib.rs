use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, HashMap, HashSet};

#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Media {
    pub uri: String,
    pub name: String,
    pub album: String,
    #[serde(default)] pub album_id: String,
    #[serde(default)] pub volume: String,
    pub mime: String,
    pub modified: i64,
    #[serde(default)] pub taken: i64,
    #[serde(default)] pub month: String,
    #[serde(default)] pub relative_path: String,
    #[serde(default = "unknown_value")] pub size: i64,
    #[serde(default = "unknown_value")] pub generation: i64,
    #[serde(default = "unknown_value")] pub added: i64,
}
fn unknown_value()->i64 { -1 }
#[derive(Default, Deserialize)]
pub struct Query {
    #[serde(default)] pub text: String,
    #[serde(default)] pub album: String,
    #[serde(default)] pub kind: String,
    #[serde(default)] pub sort: String,
    #[serde(default)] pub albums_only: bool,
    #[serde(default)] pub favorites_only: bool,
    #[serde(default)] pub favorite_keys: Vec<String>,
    #[serde(default)] pub date_from_ms: Option<i64>,
    #[serde(default)] pub date_before_ms: Option<i64>,
    #[serde(default)] pub size_min: Option<i64>,
    #[serde(default)] pub size_before: Option<i64>,
    #[serde(default)] pub format_mimes: Vec<String>,
}
#[derive(Debug, Serialize, PartialEq, Eq)]
pub struct Album { pub id: String, pub name: String, pub volume: String, pub count: usize, pub cover_uri: String, pub cover_modified: i64 }
#[derive(Debug, Serialize)]
pub struct Catalog { pub items: Vec<Media>, pub albums: Vec<Album> }

fn media_date(m:&Media)->i64 { if m.taken>0 {m.taken} else {m.modified.saturating_mul(1000)} }

// Keep exact Unicode lowercasing semantics. Reuse one buffer for ASCII names/albums.
fn contains_lowercase(value:&str,needle:&str,scratch:&mut String)->bool {
    if value.is_ascii() {
        if !needle.is_ascii(){return false;}
        scratch.clear();scratch.push_str(value);scratch.make_ascii_lowercase();
        scratch.contains(needle)
    } else {
        value.to_lowercase().contains(needle)
    }
}

pub fn catalog(mut input: Vec<Media>, q: Query) -> Catalog {
    // Borrow URI strings during deduplication, then compact the owned Vec in place.
    // Invalid rows cannot reserve an identity; the first valid occurrence wins.
    let valid:Vec<bool>={
        let mut seen=HashSet::with_capacity(input.len());
        input.iter().map(|m|m.uri.starts_with("content://")
            && (m.mime.starts_with("image/")||m.mime.starts_with("video/"))
            && seen.insert(m.uri.as_str())).collect()
    };
    let mut valid=valid.into_iter();
    let mut counts=BTreeMap::<String,Album>::new();
    let needle=q.text.trim().to_lowercase();
    let mut scratch=String::new();
    let favorite_keys:HashSet<&str>=if q.favorites_only{q.favorite_keys.iter().map(String::as_str).collect()}else{HashSet::new()};
    let formats:HashSet<String>=q.format_mimes.iter().map(|s|s.trim().to_ascii_lowercase()).collect();
    let date_filter=q.date_from_ms.is_some()||q.date_before_ms.is_some();
    let size_filter=q.size_min.is_some()||q.size_before.is_some();
    input.retain_mut(|m|{
        if !valid.next().unwrap_or(false){return false;}
        if m.album.trim().is_empty(){m.album="Sin álbum".into();}
        if m.album_id.is_empty(){m.album_id=m.album.clone();}
        // Global albums must be counted before applying any query filter.
        if let Some(entry)=counts.get_mut(m.album_id.as_str()){
            entry.count+=1;
            if m.modified>entry.cover_modified||(m.modified==entry.cover_modified&&m.uri<entry.cover_uri){
                entry.cover_uri.clone_from(&m.uri);entry.cover_modified=m.modified;
            }
        }else{
            counts.insert(m.album_id.clone(),Album{id:m.album_id.clone(),name:m.album.clone(),volume:m.volume.clone(),count:1,cover_uri:m.uri.clone(),cover_modified:m.modified});
        }
        if q.albums_only{return false;}
        if !q.album.is_empty()&&m.album_id!=q.album{return false;}
        if q.kind=="image"&&!m.mime.starts_with("image/"){return false;}
        if q.kind=="video"&&!m.mime.starts_with("video/"){return false;}
        if date_filter{
            let date=media_date(m);
            if date<=0||q.date_from_ms.is_some_and(|x|date<x)||q.date_before_ms.is_some_and(|x|date>=x){return false;}
        }
        if size_filter&&(m.size<0||q.size_min.is_some_and(|x|m.size<x)||q.size_before.is_some_and(|x|m.size>=x)){return false;}
        if q.favorites_only{
            use std::fmt::Write;
            if m.added<=0{return false;}
            scratch.clear();scratch.push_str(&m.uri);scratch.push('\n');
            if write!(&mut scratch,"{}",m.added).is_err()||!favorite_keys.contains(scratch.as_str()){return false;}
        }
        if !formats.is_empty(){
            scratch.clear();scratch.push_str(m.mime.trim());scratch.make_ascii_lowercase();
            if !formats.contains(scratch.as_str()){return false;}
        }
        if !needle.is_empty()&&!contains_lowercase(&m.name,&needle,&mut scratch)&&!contains_lowercase(&m.album,&needle,&mut scratch){return false;}
        true
    });
    // A selective query must not retain a full-catalog allocation in a cached result.
    if input.is_empty(){input=Vec::new();}
    else if input.capacity()>input.len().saturating_mul(2){input.shrink_to_fit();}
    match q.sort.as_str(){
        "name"=>{
            // Fast path for already ordered ASCII input, otherwise retain the exact
            // Unicode cached-key ordering (including URI ties).
            let ordered=input.windows(2).all(|w|{
                let a=&w[0];let b=&w[1];
                a.name.is_ascii()&&b.name.is_ascii()&&
                    a.name.bytes().map(|c|c.to_ascii_lowercase()).cmp(b.name.bytes().map(|c|c.to_ascii_lowercase()))
                    .then_with(||a.uri.cmp(&b.uri)).is_le()
            });
            if !ordered{input.sort_by_cached_key(|m|(m.name.to_lowercase(),m.uri.clone()));}
        }
        "oldest"=>input.sort_unstable_by(|a,b|media_date(a).cmp(&media_date(b)).then_with(||a.uri.cmp(&b.uri))),
        _=>input.sort_unstable_by(|a,b|media_date(b).cmp(&media_date(a)).then_with(||a.uri.cmp(&b.uri))),
    }
    Catalog{items:input,albums:counts.into_values().collect()}
}

const MAX_CATALOG_PAGE:usize=128;
fn catalog_page(c:&Catalog,offset:usize,limit:usize)->Option<&[Media]> {
    if limit==0||limit>MAX_CATALOG_PAGE||offset>c.items.len(){return None;}
    Some(&c.items[offset..offset.saturating_add(limit).min(c.items.len())])
}
#[derive(Serialize)]
struct CatalogHeader<'a> {
    albums:&'a [Album],
    index:HeaderIndex<'a>,
}
struct HeaderIndex<'a>(&'a [Media]);
impl Serialize for HeaderIndex<'_>{
    fn serialize<S:serde::Serializer>(&self,serializer:S)->Result<S::Ok,S::Error>{
        use serde::ser::SerializeSeq;
        let mut seq=serializer.serialize_seq(Some(self.0.len()))?;
        for m in self.0{seq.serialize_element(&(m.uri.as_str(),m.month.as_str(),m.mime.starts_with("image/")))?;}
        seq.end()
    }
}
fn catalog_header(c:&Catalog)->CatalogHeader<'_> {
    CatalogHeader{albums:&c.albums,index:HeaderIndex(&c.items)}
}

// A verified public snapshot owns Media exactly once. Query results store positions,
// not cloned Media strings. All search/sort caches die with that snapshot.
use std::sync::{Arc,OnceLock};
struct SearchKeys { names:Vec<String>, albums:Vec<String> }
struct PreparedCatalog {
    base:Catalog,
    keys:OnceLock<SearchKeys>,
    by_name:OnceLock<Vec<usize>>,
    by_oldest:OnceLock<Vec<usize>>,
}
impl PreparedCatalog {
    fn new(input:Vec<Media>)->Self{
        Self{base:catalog(input,Query::default()),keys:OnceLock::new(),by_name:OnceLock::new(),by_oldest:OnceLock::new()}
    }
    fn keys(&self)->&SearchKeys{
        self.keys.get_or_init(||SearchKeys{
            names:self.base.items.iter().map(|m|m.name.to_lowercase()).collect(),
            albums:self.base.items.iter().map(|m|m.album.to_lowercase()).collect(),
        })
    }
    fn order(&self,sort:&str)->Option<&[usize]>{
        match sort{
            "name"=>Some(self.by_name.get_or_init(||{
                let keys=self.keys();
                let mut indices:Vec<_>=(0..self.base.items.len()).collect();
                indices.sort_unstable_by(|&a,&b|keys.names[a].cmp(&keys.names[b]).then_with(||self.base.items[a].uri.cmp(&self.base.items[b].uri)));
                indices
            })),
            "oldest"=>Some(self.by_oldest.get_or_init(||{
                let mut indices:Vec<_>=(0..self.base.items.len()).collect();
                indices.sort_unstable_by(|&a,&b|media_date(&self.base.items[a]).cmp(&media_date(&self.base.items[b])).then_with(||self.base.items[a].uri.cmp(&self.base.items[b].uri)));
                indices
            })),
            _=>None,
        }
    }
    fn query(&self,q:Query)->Vec<usize>{
        if q.albums_only{return Vec::new();}
        let needle=q.text.trim().to_lowercase();
        let keys=if needle.is_empty(){None}else{Some(self.keys())};
        let favorites:HashSet<&str>=if q.favorites_only{q.favorite_keys.iter().map(String::as_str).collect()}else{HashSet::new()};
        let formats:HashSet<String>=q.format_mimes.iter().map(|s|s.trim().to_ascii_lowercase()).collect();
        let date_filter=q.date_from_ms.is_some()||q.date_before_ms.is_some();
        let size_filter=q.size_min.is_some()||q.size_before.is_some();
        let mut scratch=String::new();
        let mut matches=Vec::new();
        let mut check=|i:usize|{
            let m=&self.base.items[i];
            if !q.album.is_empty()&&m.album_id!=q.album{return;}
            if q.kind=="image"&&!m.mime.starts_with("image/"){return;}
            if q.kind=="video"&&!m.mime.starts_with("video/"){return;}
            if date_filter{
                let date=media_date(m);
                if date<=0||q.date_from_ms.is_some_and(|x|date<x)||q.date_before_ms.is_some_and(|x|date>=x){return;}
            }
            if size_filter&&(m.size<0||q.size_min.is_some_and(|x|m.size<x)||q.size_before.is_some_and(|x|m.size>=x)){return;}
            if q.favorites_only{
                use std::fmt::Write;
                if m.added<=0{return;}
                scratch.clear();scratch.push_str(&m.uri);scratch.push('\n');
                if write!(&mut scratch,"{}",m.added).is_err()||!favorites.contains(scratch.as_str()){return;}
            }
            if !formats.is_empty(){
                scratch.clear();scratch.push_str(m.mime.trim());scratch.make_ascii_lowercase();
                if !formats.contains(scratch.as_str()){return;}
            }
            if let Some(keys)=keys{
                if !keys.names[i].contains(&needle)&&!keys.albums[i].contains(&needle){return;}
            }
            matches.push(i);
        };
        if let Some(order)=self.order(&q.sort){for &i in order{check(i);}}
        else{for i in 0..self.base.items.len(){check(i);}}
        matches
    }
}
#[derive(Clone,Copy)]
enum ResultRows<'a>{
    Direct(&'a [Media]),
    Indexed(&'a [Media],&'a [usize]),
}
impl<'a> ResultRows<'a>{
    fn len(self)->usize{match self{Self::Direct(rows)=>rows.len(),Self::Indexed(_,indices)=>indices.len()}}
    fn get(self,i:usize)->&'a Media{match self{Self::Direct(rows)=>&rows[i],Self::Indexed(rows,indices)=>&rows[indices[i]]}}
    fn page(self,offset:usize,limit:usize)->Option<Self>{
        if limit==0||limit>MAX_CATALOG_PAGE||offset>self.len(){return None;}
        let end=offset.saturating_add(limit).min(self.len());
        Some(match self{Self::Direct(rows)=>Self::Direct(&rows[offset..end]),Self::Indexed(rows,indices)=>Self::Indexed(rows,&indices[offset..end])})
    }
}
impl Serialize for ResultRows<'_>{
    fn serialize<S:serde::Serializer>(&self,serializer:S)->Result<S::Ok,S::Error>{
        use serde::ser::SerializeSeq;
        let mut seq=serializer.serialize_seq(Some(self.len()))?;
        for i in 0..self.len(){seq.serialize_element(self.get(i))?;}
        seq.end()
    }
}
struct ResultIndex<'a>(ResultRows<'a>);
impl Serialize for ResultIndex<'_>{
    fn serialize<S:serde::Serializer>(&self,serializer:S)->Result<S::Ok,S::Error>{
        use serde::ser::SerializeSeq;
        let mut seq=serializer.serialize_seq(Some(self.0.len()))?;
        for i in 0..self.0.len(){
            let m=self.0.get(i);
            seq.serialize_element(&(m.uri.as_str(),m.month.as_str(),m.mime.starts_with("image/")))?;
        }
        seq.end()
    }
}
#[derive(Serialize)]
struct ResultHeader<'a>{albums:&'a [Album],index:ResultIndex<'a>}
enum NativeResult{
    Owned(Catalog),
    Prepared(Arc<PreparedCatalog>),
    Filtered(Arc<PreparedCatalog>,Vec<usize>),
}
impl NativeResult{
    fn rows(&self)->ResultRows<'_>{
        match self{
            Self::Owned(c)=>ResultRows::Direct(&c.items),
            Self::Prepared(p)=>ResultRows::Direct(&p.base.items),
            Self::Filtered(p,indices)=>ResultRows::Indexed(&p.base.items,indices),
        }
    }
    fn albums(&self)->&[Album]{
        match self{Self::Owned(c)=>&c.albums,Self::Prepared(p)|Self::Filtered(p,_)=>&p.base.albums}
    }
    fn header(&self)->ResultHeader<'_>{ResultHeader{albums:self.albums(),index:ResultIndex(self.rows())}}
    fn derived(&self,q:Query)->Option<Self>{
        match self{Self::Prepared(p)=>Some(Self::Filtered(Arc::clone(p),p.query(q))),_=>None}
    }
}
#[cfg(any(target_os="android",test))]
fn result_page_json(rows:ResultRows<'_>)->Result<String,serde_json::Error>{
    // Pre-size a bounded page buffer; arbitrary long fields still grow normally.
    let mut bytes=Vec::with_capacity(rows.len().saturating_mul(320));
    serde_json::to_writer(&mut bytes,&rows)?;
    // serde_json guarantees valid UTF-8. Keep safe checked conversion.
    Ok(String::from_utf8(bytes).expect("serde_json produced invalid UTF-8"))
}

/// MediaStore is the authority. The database can only contribute a row for an
/// exact, currently visible URI and generation, in the same provider epoch.
#[derive(Debug, Deserialize)]
pub struct IndexKey { pub uri:String, pub generation:i64 }

fn index_uri(uri:&str)->Option<(&str,&str)> {
    let mut parts=uri.strip_prefix("content://media/")?.split('/');
    let volume=parts.next()?;let kind=parts.next()?;
    if volume.is_empty() || !matches!(kind,"images"|"video") || parts.next()?!="media" {return None;}
    if parts.next()?.parse::<u64>().ok()?==0 || parts.next().is_some(){return None;}
    Some((volume,kind))
}
pub fn index_missing(live:Vec<IndexKey>, cached:Vec<Media>)->Result<Vec<String>, &'static str> {
    // Both input vectors outlive the borrowed lookup tables. Only missing URIs are copied.
    let mut old=HashMap::with_capacity(cached.len());
    for row in &cached {
        if old.insert(row.uri.as_str(),row).is_some(){return Err("Duplicate cached row");}
    }
    let mut seen=HashSet::with_capacity(live.len());let mut missing=Vec::new();
    for key in &live {
        let (volume,kind)=index_uri(&key.uri).ok_or("Invalid media URI")?;
        if key.generation<0 || !seen.insert(key.uri.as_str()){return Err("Invalid live identity");}
        let reusable=old.get(key.uri.as_str()).map_or(false,|row|
            row.generation==key.generation && row.volume==volume &&
            !row.name.is_empty() &&
            (if kind=="images"{row.mime.starts_with("image/")}else{row.mime.starts_with("video/")}));
        if !reusable {missing.push(key.uri.clone());}
    }
    Ok(missing)
}

// Reconciliation only consumes identity fields. Borrow JSON strings when possible
// and skip the unused display metadata instead of allocating full Media objects.
#[derive(Deserialize)]
struct CachedIdentity<'a>{
    #[serde(borrow)] uri:std::borrow::Cow<'a,str>,
    #[serde(borrow)] name:std::borrow::Cow<'a,str>,
    #[serde(borrow)] mime:std::borrow::Cow<'a,str>,
    #[serde(default,borrow)] volume:std::borrow::Cow<'a,str>,
    #[serde(default="unknown_value")] generation:i64,
    // Retain validation of the other required Media fields.
    #[serde(rename="album",borrow)] _album:std::borrow::Cow<'a,str>,
    #[serde(rename="modified")] _modified:i64,
    // Preserve the previous typed JSON contract while borrowing unused text.
    #[serde(default,rename="album_id",borrow)] _album_id:std::borrow::Cow<'a,str>,
    #[serde(default,rename="taken")] _taken:i64,
    #[serde(default,rename="month",borrow)] _month:std::borrow::Cow<'a,str>,
    #[serde(default,rename="relative_path",borrow)] _relative_path:std::borrow::Cow<'a,str>,
    #[serde(default="unknown_value",rename="size")] _size:i64,
    #[serde(default="unknown_value",rename="added")] _added:i64,
}
#[derive(Deserialize)]
struct LiveIdentity<'a>{
    #[serde(borrow)] uri:std::borrow::Cow<'a,str>,
    generation:i64,
}
#[cfg(any(target_os="android",test))]
fn reconcile_json(live:&str,cached:&str)->Result<String,Box<dyn std::error::Error>>{
    let live:Vec<LiveIdentity<'_>>=serde_json::from_str(live)?;
    let cached:Vec<CachedIdentity<'_>>=serde_json::from_str(cached)?;
    let mut old=HashMap::with_capacity(cached.len());
    for row in &cached{
        if old.insert(row.uri.as_ref(),row).is_some(){return Err("Duplicate cached row".into());}
    }
    let mut seen=HashSet::with_capacity(live.len());
    let mut missing=Vec::new();
    for key in &live{
        let uri=key.uri.as_ref();
        let (volume,kind)=index_uri(uri).ok_or("Invalid media URI")?;
        if key.generation<0||!seen.insert(uri){return Err("Invalid live identity".into());}
        let reusable=old.get(uri).is_some_and(|row|row.generation==key.generation
            &&row.volume.as_ref()==volume&&!row.name.is_empty()
            &&(if kind=="images"{row.mime.starts_with("image/")}else{row.mime.starts_with("video/")}));
        if !reusable{missing.push(uri);}
    }
    Ok(serde_json::to_string(&missing)?)
}

#[cfg(target_os = "android")]
mod android {
    use super::*;
    use jni::{objects::{JClass, JString}, sys::{jstring,jlong,jint}, JNIEnv};
    use std::sync::Mutex;
    use std::sync::atomic::{AtomicI64,Ordering};
    static NEXT:AtomicI64=AtomicI64::new(1);
    static CATALOGS:OnceLock<Mutex<HashMap<i64,Arc<NativeResult>>>>=OnceLock::new();
    fn catalogs()->&'static Mutex<HashMap<i64,Arc<NativeResult>>>{CATALOGS.get_or_init(||Mutex::new(HashMap::new()))}
    fn lookup(handle:jlong)->Option<Arc<NativeResult>>{catalogs().lock().ok()?.get(&handle).cloned()}
    fn java_json(env:&mut JNIEnv,result:Option<String>)->jstring {
        match result {
            Some(json)=>match env.new_string(json){Ok(s)=>s.into_raw(),Err(_)=>std::ptr::null_mut()},
            None=>{let _=env.throw_new("java/lang/IllegalStateException","Invalid catalog page or handle");std::ptr::null_mut()}
        }
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_openCatalog(mut env:JNIEnv,_:JClass,input:JString,query:JString)->jlong {
        let result=(||->Result<Catalog,Box<dyn std::error::Error>>{
            let input:String=env.get_string(&input)?.into();
            let query:String=env.get_string(&query)?.into();
            Ok(catalog(serde_json::from_str(&input)?,serde_json::from_str(&query)?))
        })();
        if let Ok(c)=result {
            if let Ok(mut store)=catalogs().lock(){
                let id=NEXT.fetch_add(1,Ordering::Relaxed);
                store.insert(id,Arc::new(NativeResult::Owned(c)));return id;
            }
        }
        let _=env.throw_new("java/lang/IllegalArgumentException","Invalid paged catalog");0
    }
    fn register(c:NativeResult)->Option<jlong>{
        let mut store=catalogs().lock().ok()?;
        let id=NEXT.fetch_add(1,Ordering::Relaxed);
        store.insert(id,Arc::new(c));Some(id)
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_openPreparedCatalog(mut env:JNIEnv,_:JClass,input:JString)->jlong{
        let result=(||->Result<jlong,Box<dyn std::error::Error>>{
            let input:String=env.get_string(&input)?.into();
            let rows:Vec<Media>=serde_json::from_str(&input)?;
            if rows.len()>30000{return Err("Prepared catalog exceeds row limit".into());}
            register(NativeResult::Prepared(Arc::new(PreparedCatalog::new(rows)))).ok_or_else(||"Catalog registry unavailable".into())
        })();
        match result{Ok(id)=>id,Err(_)=>{let _=env.throw_new("java/lang/IllegalArgumentException","Invalid prepared catalog");0}}
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_queryPreparedCatalog(mut env:JNIEnv,_:JClass,handle:jlong,query:JString)->jlong{
        let result=(||->Result<jlong,Box<dyn std::error::Error>>{
            let source=lookup(handle).ok_or("Invalid prepared handle")?;
            let query:String=env.get_string(&query)?.into();
            let derived=source.derived(serde_json::from_str(&query)?).ok_or("Not a prepared catalog")?;
            register(derived).ok_or_else(||"Catalog registry unavailable".into())
        })();
        match result{Ok(id)=>id,Err(_)=>{let _=env.throw_new("java/lang/IllegalArgumentException","Invalid prepared query");0}}
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_catalogHeader(mut env:JNIEnv,_:JClass,handle:jlong)->jstring {
        java_json(&mut env,lookup(handle).and_then(|c|serde_json::to_string(&c.header()).ok()))
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_catalogPage(mut env:JNIEnv,_:JClass,handle:jlong,offset:jint,limit:jint)->jstring {
        let result=lookup(handle).and_then(|c|{let page=c.rows().page(usize::try_from(offset).ok()?,usize::try_from(limit).ok()?)?;result_page_json(page).ok()});
        java_json(&mut env,result)
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_closeCatalog(_env:JNIEnv,_:JClass,handle:jlong){
        if let Ok(mut store)=catalogs().lock(){store.remove(&handle);}
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_indexMissing(mut env: JNIEnv, _: JClass, live: JString, cached: JString) -> jstring {
        let result = (|| -> Result<String, Box<dyn std::error::Error>> {
            let live:String=env.get_string(&live)?.into();
            let cached:String=env.get_string(&cached)?.into();
            reconcile_json(&live,&cached)
        })();
        match result {
            Ok(json)=>match env.new_string(json){Ok(s)=>s.into_raw(),Err(_)=>std::ptr::null_mut()},
            Err(_)=>{let _=env.throw_new("java/lang/IllegalArgumentException","Invalid index snapshot");std::ptr::null_mut()}
        }
    }
    #[no_mangle]
    pub extern "system" fn Java_io_galleryrs_app_NativeCore_catalog(mut env: JNIEnv, _: JClass, input: JString, query: JString) -> jstring {
        let result = (|| -> Result<String, Box<dyn std::error::Error>> {
            let input: String = env.get_string(&input)?.into();
            let query: String = env.get_string(&query)?.into();
            Ok(serde_json::to_string(&catalog(serde_json::from_str(&input)?, serde_json::from_str(&query)?))?)
        })();
        match result {
            Ok(json) => match env.new_string(json) { Ok(s) => s.into_raw(), Err(_) => std::ptr::null_mut() },
            Err(_) => { let _ = env.throw_new("java/lang/IllegalArgumentException", "Invalid gallery catalog input"); std::ptr::null_mut() }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    fn reference_catalog(input: Vec<Media>, q: Query) -> Catalog {
    let mut seen = HashSet::new();
    let mut counts = BTreeMap::<String, Album>::new();
    let needle = q.text.trim().to_lowercase();
    let favorite_keys:HashSet<&str>=q.favorite_keys.iter().map(String::as_str).collect();
    let formats:HashSet<String>=q.format_mimes.iter().map(|s|s.trim().to_ascii_lowercase()).collect();
    let mut items = Vec::new();
    for mut m in input {
        if !m.uri.starts_with("content://") || !(m.mime.starts_with("image/") || m.mime.starts_with("video/")) || !seen.insert(m.uri.clone()) { continue; }
        if m.album.trim().is_empty() { m.album = "Sin álbum".into(); }
        if m.album_id.is_empty() { m.album_id = m.album.clone(); }
        // Borrow the album identifier on hits instead of allocating a temporary String per row.
        if let Some(entry)=counts.get_mut(m.album_id.as_str()) {
            entry.count+=1;
            if m.modified>entry.cover_modified || (m.modified==entry.cover_modified && m.uri<entry.cover_uri) {
                entry.cover_uri.clone_from(&m.uri); entry.cover_modified=m.modified;
            }
        } else {
            counts.insert(m.album_id.clone(), Album { id:m.album_id.clone(), name:m.album.clone(), volume:m.volume.clone(), count:1, cover_uri:m.uri.clone(), cover_modified:m.modified });
        }
        if q.albums_only { continue; }
        if q.favorites_only && (m.added<=0 || !favorite_keys.contains(format!("{}\n{}",m.uri,m.added).as_str())) {continue;}
        if !q.album.is_empty() && m.album_id != q.album { continue; }
        if q.kind == "image" && !m.mime.starts_with("image/") { continue; }
        if q.kind == "video" && !m.mime.starts_with("video/") { continue; }
        if !formats.is_empty() && !formats.contains(&m.mime.trim().to_ascii_lowercase()) {continue;}
        if !needle.is_empty() && !m.name.to_lowercase().contains(&needle) && !m.album.to_lowercase().contains(&needle) { continue; }
        let date=media_date(&m);
        if (q.date_from_ms.is_some()||q.date_before_ms.is_some()) && (date<=0||q.date_from_ms.is_some_and(|x|date<x)||q.date_before_ms.is_some_and(|x|date>=x)) {continue;}
        if (q.size_min.is_some()||q.size_before.is_some()) && (m.size<0||q.size_min.is_some_and(|x|m.size<x)||q.size_before.is_some_and(|x|m.size>=x)) {continue;}
        items.push(m);
    }
    match q.sort.as_str() {
        "name" => items.sort_by_cached_key(|m| (m.name.to_lowercase(), m.uri.clone())),
        "oldest" => items.sort_unstable_by(|a,b| media_date(a).cmp(&media_date(b)).then_with(|| a.uri.cmp(&b.uri))),
        _ => items.sort_unstable_by(|a,b| media_date(b).cmp(&media_date(a)).then_with(|| a.uri.cmp(&b.uri))),
    }
    Catalog { items, albums: counts.into_values().collect() }
}

    fn item(id: u8, name: &str, album: &str, mime: &str, modified: i64) -> Media {
        Media { uri: format!("content://media/external/{id}"), name: name.into(), album: album.into(), album_id: String::new(), volume: String::new(), mime: mime.into(), modified, taken:0, month:String::new(),relative_path:String::new(),size:-1,generation:-1,added:-1 }
    }
    fn sample() -> Vec<Media> { vec![item(1,"Foto.jpg","Cámara","image/jpeg",1),item(2,"Video.mp4","Cámara","video/mp4",3),item(3,"Captura.png","Capturas","image/png",2)] }
    #[test] fn mutation_identity_survives_catalog_roundtrip() {
        let mut m=item(1,"Foto.jpg","DCIM/Camera/","image/jpeg",42);
        m.relative_path="DCIM/Camera/".into();m.size=2147483648;m.generation=777;
        let serialized=serde_json::to_string(&vec![m.clone()]).unwrap();
        let input:Vec<Media>=serde_json::from_str(&serialized).unwrap();
        let c=catalog(input,Query::default());assert_eq!(c.items[0].relative_path,m.relative_path);
        assert_eq!(c.items[0].size,m.size);assert_eq!(c.items[0].generation,m.generation);
        let old:Media=serde_json::from_str(r#"{"uri":"content://media/external/1","name":"a.jpg","album":"A","mime":"image/jpeg","modified":1}"#).unwrap();
        assert_eq!(old.size,-1);assert_eq!(old.generation,-1);
    }
    fn indexed(id:u8,generation:i64)->Media {
        let mut m=item(id,"Foto.jpg","DCIM/","image/jpeg",1);
        m.uri=format!("content://media/external_primary/images/media/{id}");
        m.volume="external_primary".into();
        m.album_id=format!("{}|{}",m.volume,m.album);
        m.relative_path=m.album.clone();m.generation=generation;m
    }
    fn key(m:&Media)->IndexKey{IndexKey{uri:m.uri.clone(),generation:m.generation}}
    #[test] fn index_reuses_only_current_generations(){
        let a=indexed(1,4);let b=indexed(2,5);let stale=indexed(2,3);let removed=indexed(3,6);let added=indexed(4,7);
        assert_eq!(index_missing(vec![key(&a),key(&b),key(&added)],vec![a.clone(),stale,removed]).unwrap(),vec![b.uri,added.uri]);
    }
    #[test] fn index_never_returns_cached_only_rows(){
        assert!(index_missing(vec![],vec![indexed(1,2)]).unwrap().is_empty());
    }
    #[test] fn index_rejects_invalid_and_duplicate_live_keys(){
        let m=indexed(1,4);
        assert!(index_missing(vec![key(&m),key(&m)],vec![]).is_err());
        assert!(index_missing(vec![IndexKey{uri:"file:///private".into(),generation:1}],vec![]).is_err());
        assert!(index_missing(vec![IndexKey{uri:m.uri,generation:-1}],vec![]).is_err());
    }
    #[test] fn index_rejects_wrong_volume_or_mime(){
        let a=indexed(1,4);let mut wrong=a.clone();wrong.volume="other".into();
        assert_eq!(index_missing(vec![key(&a)],vec![wrong]).unwrap(),vec![a.uri.clone()]);
        let mut wrong=a.clone();wrong.mime="video/mp4".into();
        assert_eq!(index_missing(vec![key(&a)],vec![wrong]).unwrap(),vec![a.uri]);
    }
    #[test] fn index_cold_scan_and_duplicate_cache(){
        let a=indexed(1,4);
        assert_eq!(index_missing(vec![key(&a)],vec![]).unwrap(),vec![a.uri.clone()]);
        assert!(index_missing(vec![key(&a)],vec![a.clone(),a]).is_err());
    }
    #[test] fn favorites_only_visible_and_matching_added(){
        let mut a=indexed(1,4);a.added=100;
        let mut b=indexed(2,5);b.added=200;
        let keys=vec![format!("{}\n100",a.uri),format!("{}\n999",b.uri),"content://media/absent/images/media/3\n300".into()];
        let result=catalog(vec![a.clone(),b],Query{favorites_only:true,favorite_keys:keys.clone(),..Default::default()});
        assert_eq!(result.items,vec![a.clone()]);
        assert_eq!(result.albums.iter().map(|x|x.count).sum::<usize>(),2);
        a.name="Renamed.jpg".into();a.generation=99;
        assert_eq!(catalog(vec![a.clone()],Query{favorites_only:true,favorite_keys:keys.clone(),..Default::default()}).items,vec![a.clone()]);
        a.added=101;
        assert!(catalog(vec![a],Query{favorites_only:true,favorite_keys:keys,..Default::default()}).items.is_empty());
    }
    #[test] fn favorite_filter_composes_with_search_and_kind(){
        let mut a=indexed(1,1);a.added=100;
        let keys=vec![format!("{}\n100",a.uri)];
        assert!(catalog(vec![a.clone()],Query{favorites_only:true,favorite_keys:keys.clone(),kind:"video".into(),..Default::default()}).items.is_empty());
        assert!(catalog(vec![a],Query{favorites_only:true,favorite_keys:keys,text:"not matching".into(),..Default::default()}).items.is_empty());
    }
    #[test] fn newest_first() { assert_eq!(catalog(sample(),Query::default()).items[0].name,"Video.mp4"); }
    #[test] fn advanced_date_bounds_and_unknown(){
        let mut a=item(1,"a.jpg","A","image/jpeg",2);
        let mut b=item(2,"b.jpg","A","image/jpeg",3);b.taken=4000;
        let c=item(3,"c.jpg","A","image/jpeg",0);
        a.taken=0;
        let r=catalog(vec![a,b,c],Query{date_from_ms:Some(2000),date_before_ms:Some(4000),..Default::default()});
        assert_eq!(r.items.len(),1);assert_eq!(r.items[0].name,"a.jpg");
        assert_eq!(r.albums[0].count,3);
    }
    #[test] fn advanced_size_bounds_and_unknown(){
        let mut a=item(1,"a.jpg","A","image/jpeg",1);a.size=0;
        let mut b=item(2,"b.jpg","A","image/jpeg",1);b.size=1048576;
        let c=item(3,"c.jpg","A","image/jpeg",1);
        let r=catalog(vec![a.clone(),b.clone(),c.clone()],Query{size_min:Some(0),size_before:Some(1048576),..Default::default()});
        assert_eq!(r.items.len(),1);assert_eq!(r.items[0].name,"a.jpg");
        let r=catalog(vec![a,b,c],Query{size_min:Some(1048576),..Default::default()});
        assert_eq!(r.items.len(),1);assert_eq!(r.items[0].name,"b.jpg");
    }
    #[test] fn advanced_filters_combine_with_favorites_and_album(){
        let mut a=indexed(1,1);a.added=100;a.size=50;a.taken=5000;
        let mut b=a.clone();b.uri="content://media/external_primary/images/media/2".into();b.size=100;
        let mut c=a.clone();c.uri="content://media/external_primary/images/media/3".into();
        let keys=vec![format!("{}\n{}",a.uri,a.added),format!("{}\n{}",b.uri,b.added)];
        let r=catalog(vec![a.clone(),b,c],Query{favorites_only:true,favorite_keys:keys,album:a.album_id.clone(),kind:"image".into(),text:"foto".into(),date_from_ms:Some(4000),size_before:Some(100),..Default::default()});
        assert_eq!(r.items,vec![a]);
    }
    #[test] fn format_filter_uses_exact_mime_and_aliases(){
        let a=item(1,"photo.jpg","A","image/jpeg",1);
        let b=item(2,"photo.jpeg","A","image/jpg",2);
        let c=item(3,"misnamed.jpg","A","image/png",3);
        let d=item(4,"unknown.jpg","A","image/*",4);
        let r=catalog(vec![a,b,c,d],Query{format_mimes:vec!["image/jpeg".into(),"image/jpg".into()],..Default::default()});
        assert_eq!(r.items.iter().map(|m|m.name.as_str()).collect::<Vec<_>>(),vec!["photo.jpeg","photo.jpg"]);
        assert_eq!(r.albums[0].count,4);
    }
    #[test] fn format_filter_combines_with_other_filters(){
        let mut a=indexed(1,1);a.added=100;a.size=50;a.taken=5000;
        let mut b=a.clone();b.uri="content://media/external_primary/images/media/2".into();b.mime="image/png".into();
        let keys=vec![format!("{}\n{}",a.uri,a.added),format!("{}\n{}",b.uri,b.added)];
        let r=catalog(vec![a.clone(),b],Query{format_mimes:vec!["image/jpeg".into()],favorites_only:true,favorite_keys:keys,album:a.album_id.clone(),kind:"image".into(),text:"foto".into(),date_from_ms:Some(4000),size_before:Some(100),..Default::default()});
        assert_eq!(r.items,vec![a]);
    }
    #[test] fn paged_catalog_preserves_order_and_exact_boundaries(){
        let input=(0..301).map(|n|{
            let mut m=item(1,"Foto.jpg","A","image/jpeg",n);
            m.uri=format!("content://media/external/images/media/{}",n+1);m
        }).collect();
        let c=catalog(input,Query::default());
        let mut joined=Vec::new();
        for offset in (0..c.items.len()).step_by(MAX_CATALOG_PAGE){joined.extend_from_slice(catalog_page(&c,offset,MAX_CATALOG_PAGE).unwrap());}
        assert_eq!(joined,c.items);
        assert_eq!(catalog_page(&c,256,128).unwrap().len(),45);
        assert!(catalog_page(&c,301,128).unwrap().is_empty());
        assert!(catalog_page(&c,302,128).is_none());
        assert!(catalog_page(&c,0,129).is_none());
        assert!(catalog_page(&c,0,0).is_none());
    }
    #[test] fn paged_header_matches_filtered_items_and_global_albums(){
        let c=catalog(sample(),Query{kind:"video".into(),..Default::default()});
        let h=catalog_header(&c);
        let index=serde_json::to_value(&h.index).unwrap();assert_eq!(index.as_array().unwrap().len(),1);assert_eq!(index[0][0].as_str(),Some(c.items[0].uri.as_str()));assert_eq!(index[0][2].as_bool(),Some(false));
        assert_eq!(h.albums.iter().map(|a|a.count).sum::<usize>(),3);
        assert_eq!(catalog_page(&c,0,128).unwrap(),c.items.as_slice());
    }
    #[test] fn paged_empty_catalog_is_valid(){
        let c=catalog(Vec::new(),Query::default());
        assert!(serde_json::to_value(&catalog_header(&c).index).unwrap().as_array().unwrap().is_empty());assert!(catalog_page(&c,0,128).unwrap().is_empty());
    }
    #[test] fn filters_kind() { assert_eq!(catalog(sample(),Query{kind:"image".into(),..Default::default()}).items.len(),2); }
    #[test] fn search_case_insensitive() { assert_eq!(catalog(sample(),Query{text:"FOTO".into(),..Default::default()}).items[0].name,"Foto.jpg"); }
    #[test] fn album_filter() { assert_eq!(catalog(sample(),Query{album:"Capturas".into(),..Default::default()}).items.len(),1); }
    #[test] fn album_counts_are_global() { let c=catalog(sample(),Query{kind:"video".into(),..Default::default()}); assert_eq!(c.albums.iter().map(|a|a.count).sum::<usize>(),3); }
    #[test] fn duplicate_uris_removed() { let mut s=sample(); s.push(s[0].clone()); assert_eq!(catalog(s,Query::default()).items.len(),3); }
    #[test] fn rejects_non_media_and_non_content() { let mut s=sample(); let mut bad=item(4,"bad","Cámara","image/jpeg",4); bad.uri="file:///tmp/a".into(); s.push(bad); s.push(item(5,"note","Cámara","text/plain",5)); assert_eq!(catalog(s,Query::default()).items.len(),3); }
    #[test] fn oldest_first() { assert_eq!(catalog(sample(),Query{sort:"oldest".into(),..Default::default()}).items[0].name,"Foto.jpg"); }
    #[test] fn same_album_path_on_different_volumes() {
        let mut a=item(1,"A.jpg","DCIM/Camera/","image/jpeg",1);
        a.album_id="external_primary|DCIM/Camera/".into(); a.volume="external_primary".into();
        let mut b=item(2,"B.jpg","DCIM/Camera/","image/jpeg",2);
        b.album_id="ABCD-1234|DCIM/Camera/".into(); b.volume="ABCD-1234".into();
        let data=vec![a,b];
        let result=catalog(data.clone(),Query::default());
        assert_eq!(result.albums.len(),2);
        assert!(result.albums.iter().all(|album| album.count==1));
        let result=catalog(data,Query{album:"ABCD-1234|DCIM/Camera/".into(),..Default::default()});
        assert_eq!(result.items.len(),1); assert_eq!(result.items[0].name,"B.jpg");
    }
    #[test] fn search_by_display_album_with_separate_id() {
        let mut a=item(1,"A.jpg","Cámara","image/jpeg",1);
        a.album_id="external_primary|DCIM/Camera/".into();
        assert_eq!(catalog(vec![a],Query{text:"CÁMARA".into(),..Default::default()}).items.len(),1);
    }
    #[test] fn deterministic_ties() {
        let mut a=item(2,"a.JPG","A","image/jpeg",1);
        let b=item(1,"A.jpg","A","image/jpeg",1);
        a.album_id="a".into();
        for order in ["name","newest","oldest"] {
            let c=catalog(vec![a.clone(),b.clone()],Query{sort:order.into(),..Default::default()});
            assert_eq!(c.items[0].uri,b.uri);
        }
    }
    #[test] fn blank_query_matches_all() {
        assert_eq!(catalog(sample(),Query{text:"   ".into(),..Default::default()}).items.len(),3);
    }

    // Deterministic, realistic mixed-volume catalog fixture. No real filenames or media bytes.
    fn performance_fixture(n:usize)->Vec<Media>{
        (0..n).map(|i|{
            let video=i%5==0;
            let volume=if i%2==0{"external_primary"}else{"0123-4567"};
            let album=format!("DCIM/Album-{:02}/",i%20);
            Media{
                uri:format!("content://media/{}/{}/media/{}",volume,if video{"video"}else{"images"},i+1),
                name:format!("Media-{i:05}.{}",if video{"mp4"}else{"jpg"}),
                album:album.clone(),album_id:format!("{volume}|{album}"),volume:volume.into(),
                mime:if video{"video/mp4".into()}else{"image/jpeg".into()},
                modified:1_700_000_000+i as i64,taken:(1_700_000_000+i as i64)*1000,
                month:"2023-11".into(),relative_path:album,size:if video{50_000_000}else{2_000_000},
                generation:10,added:1_700_000_000+i as i64
            }
        }).collect()
    }
    fn check_performance_catalog(n:usize){
        let data=performance_fixture(n);
        let c=catalog(data.clone(),Query::default());
        assert_eq!(c.items.len(),n);assert_eq!(c.albums.len(),20);
        assert_eq!(c.albums.iter().map(|a|a.count).sum::<usize>(),n);
        assert!(c.items.windows(2).all(|w|media_date(&w[0])>=media_date(&w[1])));
        let header=catalog_header(&c);let index=serde_json::to_value(&header.index).unwrap();assert_eq!(index.as_array().unwrap().len(),n);
        let mut offset=0;
        while offset<n{
            let p=catalog_page(&c,offset,MAX_CATALOG_PAGE).unwrap();
            assert!(!p.is_empty()&&p.len()<=MAX_CATALOG_PAGE);
            assert_eq!(Some(p[0].uri.as_str()),index[offset][0].as_str());offset+=p.len();
        }
        assert_eq!(offset,n);assert!(catalog_page(&c,n,128).unwrap().is_empty());
        let video=catalog(data.clone(),Query{kind:"video".into(),..Default::default()});
        assert_eq!(video.items.len(),n/5);
        let name=catalog(data.clone(),Query{text:"Media-00042.jpg".into(),..Default::default()});
        assert_eq!(name.items.len(),1);
        let keys=||data.iter().enumerate().filter(|(i,_)|i%10!=0).map(|(i,m)|IndexKey{uri:m.uri.clone(),generation:if i%10==1{11}else{10}}).collect::<Vec<_>>();
        assert_eq!(index_missing(keys(),data.clone()).unwrap().len(),n/10);
        assert_eq!(index_missing(keys(),Vec::new()).unwrap().len(),n-n/10);
    }
    #[derive(Serialize)]
    struct ReferenceHeader<'a>{
        albums:&'a [Album],
        index:Vec<(&'a str,&'a str,bool)>,
    }
    fn reference_header(c:&Catalog)->ReferenceHeader<'_>{
        ReferenceHeader{albums:&c.albums,index:c.items.iter().map(|m|(m.uri.as_str(),m.month.as_str(),m.mime.starts_with("image/"))).collect()}
    }
    fn assert_catalog_equivalence(data:&[Media],query:&str){
        let expected=reference_catalog(data.to_vec(),serde_json::from_str(query).unwrap());
        let actual=catalog(data.to_vec(),serde_json::from_str(query).unwrap());
        assert_eq!(actual.items,expected.items,"items for {query}");
        assert_eq!(actual.albums,expected.albums,"albums for {query}");
        assert_eq!(serde_json::to_string(&catalog_header(&actual)).unwrap(),
            serde_json::to_string(&reference_header(&expected)).unwrap(),"header for {query}");
        for offset in (0..actual.items.len()).step_by(MAX_CATALOG_PAGE){
            assert_eq!(catalog_page(&actual,offset,MAX_CATALOG_PAGE),catalog_page(&expected,offset,MAX_CATALOG_PAGE));
        }
    }
    #[test]
    fn optimized_catalog_matches_reference_on_mixed_and_unicode_data(){
        let mut data=performance_fixture(1000);
        data[0].name="CÁMARA İ ΣΟΣ.jpg".into();data[0].album="Álbum".into();
        data[1].name="cámara i Σοσ.JPG".into();data[1].album="  ".into();data[1].album_id.clear();
        data[2].name="CAMERA.jpg".into();data[2].modified=data[3].modified;data[2].taken=data[3].taken;
        data[3].name=data[2].name.clone();data[3].size=-1;
        data[4].taken=i64::MAX;data[4].modified=i64::MAX;
        let mut duplicate=data[5].clone();duplicate.name="first invalid occurrence".into();duplicate.mime="text/plain".into();
        data.insert(0,duplicate);
        let mut duplicate=data[6].clone();duplicate.name="later duplicate".into();data.push(duplicate);
        let mut invalid=data[7].clone();invalid.uri="file:///private/a.jpg".into();data.push(invalid);
        let favorite=format!("{}\n{}",data[1].uri,data[1].added);
        let favorite_query=serde_json::json!({"favorites_only":true,"favorite_keys":[favorite,"bad\n1"],"kind":"video","text":"cámara"}).to_string();
        let queries=["{}",r#"{"sort":"oldest"}"#,r#"{"sort":"name"}"#,r#"{"albums_only":true}"#,
            r#"{"text":"  CÁMARA  "}"#,r#"{"text":"ΣΟΣ"}"#,r#"{"text":"İ"}"#,r#"{"text":"CAMERA"}"#,
            r#"{"text":"not present"}"#,r#"{"kind":"video","sort":"name"}"#,
            r#"{"format_mimes":[" IMAGE/JPEG "],"size_min":0,"size_before":3000000}"#,
            r#"{"date_from_ms":1700000000000,"date_before_ms":1700000020000}"#,
            favorite_query.as_str()];
        for query in queries{assert_catalog_equivalence(&data,query);}
        data.reverse();
        for query in queries{assert_catalog_equivalence(&data,query);}
        // Deterministic permutation, no dependency or machine-specific random fixture.
        let mut seed=123456789u64;
        for i in (1..data.len()).rev(){
            seed=seed.wrapping_mul(6364136223846793005).wrapping_add(1);
            data.swap(i,(seed as usize)%(i+1));
        }
        for query in queries{assert_catalog_equivalence(&data,query);}
        assert_catalog_equivalence(&[],r#"{"sort":"name"}"#);
    }
    #[test]
    fn optimized_search_preserves_unicode_lowercase(){
        let mut scratch=String::new();
        for value in ["ABC","abC.jpg","CÁMARA","İstanbul","ΟΣ","ΣΟΣ","Straße","a\u{0301}","写真",""]{
            for query in ["","a","ABC","cámara","i","İ","ος","σος","straße","写真","missing"]{
                let needle=query.to_lowercase();
                assert_eq!(contains_lowercase(value,&needle,&mut scratch),value.to_lowercase().contains(&needle));
            }
        }
    }
    // A/B comparison isolates CPU/load variance with the exact pre-RC8.2 catalog.
    // It is separate from the historical baseline (same six phases, unchanged).
    #[test]
    #[ignore]
    fn performance_paired(){
        use std::{hint::black_box,time::Instant};
        fn paired(n:usize,phase:&str,mut old:impl FnMut(),mut new:impl FnMut()){
            fn time(f:&mut impl FnMut())->u128{let start=Instant::now();f();start.elapsed().as_micros()}
            old();new();
            let mut a=Vec::with_capacity(9);let mut b=Vec::with_capacity(9);
            for i in 0..9{
                if i%2==0{a.push(time(&mut old));b.push(time(&mut new));}
                else{b.push(time(&mut new));a.push(time(&mut old));}
            }
            a.sort_unstable();b.sort_unstable();
            println!("GALLERY_AB,{n},{phase},{},{},{},{}",a[4],b[4],a[8],b[8]);
        }
        for n in [1000usize,10000]{
            let data=performance_fixture(n);
            let raw=serde_json::to_string(&data).unwrap();
            let c=catalog(data.clone(),Query::default());
            paired(n,"decode_and_catalog",
                ||{black_box(reference_catalog(serde_json::from_str(&raw).unwrap(),Query::default()));},
                ||{black_box(catalog(serde_json::from_str(&raw).unwrap(),Query::default()));});
            paired(n,"search_name",
                ||{black_box(reference_catalog(data.clone(),Query{text:"Media-00042.jpg".into(),..Default::default()}));},
                ||{black_box(catalog(data.clone(),Query{text:"Media-00042.jpg".into(),..Default::default()}));});
            paired(n,"sort_name",
                ||{black_box(reference_catalog(data.clone(),Query{sort:"name".into(),..Default::default()}));},
                ||{black_box(catalog(data.clone(),Query{sort:"name".into(),..Default::default()}));});
            paired(n,"header_json",
                ||{black_box(serde_json::to_string(&reference_header(&c)).unwrap());},
                ||{black_box(serde_json::to_string(&catalog_header(&c)).unwrap());});
            let mut shuffled=data.clone();let mut seed=123456789u64;
            for i in (1..shuffled.len()).rev(){seed=seed.wrapping_mul(6364136223846793005).wrapping_add(1);shuffled.swap(i,(seed as usize)%(i+1));}
            paired(n,"sort_name_shuffled",
                ||{black_box(reference_catalog(shuffled.clone(),Query{sort:"name".into(),..Default::default()}));},
                ||{black_box(catalog(shuffled.clone(),Query{sort:"name".into(),..Default::default()}));});
        }
    }
    fn assert_prepared_equivalence(data:&[Media],query:&str){
        let expected=catalog(data.to_vec(),serde_json::from_str(query).unwrap());
        let base=NativeResult::Prepared(Arc::new(PreparedCatalog::new(data.to_vec())));
        let actual=base.derived(serde_json::from_str(query).unwrap()).unwrap();
        // A filtered handle remains valid after the parent handle is closed.
        drop(base);
        assert_eq!(actual.albums(),expected.albums.as_slice());
        assert_eq!(actual.rows().len(),expected.items.len());
        assert_eq!(serde_json::to_string(&actual.header()).unwrap(),serde_json::to_string(&catalog_header(&expected)).unwrap());
        for offset in (0..expected.items.len()).step_by(MAX_CATALOG_PAGE){
            assert_eq!(result_page_json(actual.rows().page(offset,128).unwrap()).unwrap(),
                serde_json::to_string(catalog_page(&expected,offset,128).unwrap()).unwrap());
        }
        assert!(actual.rows().page(expected.items.len()+1,128).is_none());
        assert!(actual.rows().page(0,129).is_none());
        assert_eq!(result_page_json(actual.rows().page(expected.items.len(),128).unwrap()).unwrap(),"[]");
        assert!(actual.derived(Query::default()).is_none());
    }
    #[test]
    fn prepared_queries_match_owned_catalog(){
        let mut data=performance_fixture(1000);
        data[0].name="CÁMARA ΣΟΣ İ.jpg".into();
        data[1].album="Álbum".into();
        data[2].album=" ".into();data[2].album_id.clear();
        data[3].taken=data[4].taken;data[3].modified=data[4].modified;
        data[3].name=data[4].name.clone();
        data[5].size=-1;
        let duplicate=data[6].clone();data.push(duplicate);
        let mut invalid=data[7].clone();invalid.mime="text/plain".into();data.insert(0,invalid);
        let favorite=serde_json::json!({"favorites_only":true,"favorite_keys":[format!("{}\n{}",data[1].uri,data[1].added)]}).to_string();
        let queries=["{}",r#"{"sort":"oldest"}"#,r#"{"sort":"name"}"#,r#"{"albums_only":true}"#,
            r#"{"text":"cámara"}"#,r#"{"text":"ΣΟΣ","sort":"name"}"#,r#"{"text":"İ"}"#,
            r#"{"text":"not present"}"#,r#"{"kind":"video","sort":"oldest"}"#,
            r#"{"size_min":0,"size_before":3000000,"format_mimes":[" IMAGE/JPEG "]}"#,
            r#"{"date_from_ms":1700000000000,"date_before_ms":1700000020000}"#,favorite.as_str()];
        for q in queries{assert_prepared_equivalence(&data,q);}
        data.reverse();
        for q in queries{assert_prepared_equivalence(&data,q);}
        assert_prepared_equivalence(&[], "{}");
        // Repeat different queries against one snapshot, never reuse another snapshot's rows.
        let p=PreparedCatalog::new(data.clone());
        for q in queries{
            let rows=p.query(serde_json::from_str(q).unwrap());
            let expected=catalog(data.clone(),serde_json::from_str(q).unwrap());
            assert_eq!(rows.iter().map(|&i|&p.base.items[i]).collect::<Vec<_>>(),expected.items.iter().collect::<Vec<_>>());
        }
        assert!(PreparedCatalog::new(Vec::new()).query(Query::default()).is_empty());
    }
    #[test]
    fn borrowed_reconciliation_matches_reference(){
        let mut rows=performance_fixture(1000);
        rows[1].name="Foto \"con comillas\".jpg".into();
        rows[2].name.clear();
        let live=serde_json::json!(rows.iter().enumerate().map(|(i,m)|serde_json::json!({"uri":m.uri,"generation":if i%10==0{m.generation+1}else{m.generation}})).collect::<Vec<_>>()).to_string();
        let cached=serde_json::to_string(&rows).unwrap();
        let expected=index_missing(serde_json::from_str(&live).unwrap(),serde_json::from_str(&cached).unwrap()).unwrap();
        assert_eq!(serde_json::from_str::<Vec<String>>(&reconcile_json(&live,&cached).unwrap()).unwrap(),expected);
        assert!(reconcile_json(r#"[{"uri":"file:///private","generation":1}]"#,&cached).is_err());
        let duplicate=serde_json::json!([{"uri":rows[0].uri,"generation":1},{"uri":rows[0].uri,"generation":2}]).to_string();
        assert!(reconcile_json(&duplicate,&cached).is_err());
        assert!(reconcile_json("[]",&serde_json::to_string(&vec![rows[0].clone(),rows[0].clone()]).unwrap()).is_err());
        let mut malformed=serde_json::to_value(&rows[..1]).unwrap();
        malformed[0]["size"]=serde_json::json!("not an integer");
        assert!(reconcile_json("[]",&malformed.to_string()).is_err());
    }
    #[test]
    #[ignore]
    fn performance_advanced(){
        use std::{hint::black_box,time::Instant};
        fn paired(n:usize,phase:&str,mut old:impl FnMut(),mut new:impl FnMut()){
            fn time(f:&mut impl FnMut())->u128{let start=Instant::now();f();start.elapsed().as_micros()}
            old();new();
            let mut a=Vec::with_capacity(9);let mut b=Vec::with_capacity(9);
            for i in 0..9{
                if i%2==0{a.push(time(&mut old));b.push(time(&mut new));}
                else{b.push(time(&mut new));a.push(time(&mut old));}
            }
            a.sort_unstable();b.sort_unstable();
            println!("GALLERY_AB,{n},{phase},{},{},{},{}",a[4],b[4],a[8],b[8]);
        }
        fn owned_payload(c:&Catalog)->(String,String){
            (serde_json::to_string(&catalog_header(c)).unwrap(),
             serde_json::to_string(catalog_page(c,0,128).unwrap()).unwrap())
        }
        fn shared_payload(c:&NativeResult)->(String,String){
            (serde_json::to_string(&c.header()).unwrap(),result_page_json(c.rows().page(0,128).unwrap()).unwrap())
        }
        for n in [1000usize,10000]{
            let data=performance_fixture(n);
            let raw=serde_json::to_string(&data).unwrap();
            let live=serde_json::json!(data.iter().enumerate().map(|(i,m)|serde_json::json!({"uri":m.uri,"generation":if i%10==0{m.generation+1}else{m.generation}})).collect::<Vec<_>>()).to_string();
            let source=NativeResult::Prepared(Arc::new(PreparedCatalog::new(serde_json::from_str(&raw).unwrap())));
            let direct=catalog(data.clone(),Query::default());
            assert_eq!(owned_payload(&direct),shared_payload(&source));
            for (phase,query) in [
                ("warm_search",r#"{"text":"Media-00042.jpg"}"#),
                ("warm_sort",r#"{"sort":"name"}"#),
                ("warm_album",r#"{"album":"external_primary|DCIM/Album-02/"}"#),
                ("warm_combined",r#"{"text":"Media-00","kind":"image","format_mimes":["image/jpeg"],"size_before":3000000,"sort":"oldest"}"#)
            ]{
                let old=catalog(serde_json::from_str(&raw).unwrap(),serde_json::from_str(query).unwrap());
                let new=source.derived(serde_json::from_str(query).unwrap()).unwrap();
                assert_eq!(owned_payload(&old),shared_payload(&new));
                paired(n,phase,
                    ||{let c=catalog(serde_json::from_str(&raw).unwrap(),serde_json::from_str(query).unwrap());black_box(owned_payload(&c));},
                    ||{let c=source.derived(serde_json::from_str(query).unwrap()).unwrap();black_box(shared_payload(&c));});
            }
            paired(n,"cold_catalog",
                ||{let c=catalog(serde_json::from_str(&raw).unwrap(),Query::default());black_box(owned_payload(&c));},
                ||{let c=NativeResult::Prepared(Arc::new(PreparedCatalog::new(serde_json::from_str(&raw).unwrap())));black_box(shared_payload(&c));});
            paired(n,"all_pages",
                ||{for offset in (0..n).step_by(128){black_box(serde_json::to_string(catalog_page(&direct,offset,128).unwrap()).unwrap());}},
                ||{for offset in (0..n).step_by(128){black_box(result_page_json(source.rows().page(offset,128).unwrap()).unwrap());}});
            let reference=serde_json::to_string(&index_missing(serde_json::from_str(&live).unwrap(),serde_json::from_str(&raw).unwrap()).unwrap()).unwrap();
            assert_eq!(reference,reconcile_json(&live,&raw).unwrap());
            paired(n,"reconcile_json",
                ||{black_box(serde_json::to_string(&index_missing(serde_json::from_str(&live).unwrap(),serde_json::from_str(&raw).unwrap()).unwrap()).unwrap());},
                ||{black_box(reconcile_json(&live,&raw).unwrap());});
        }
    }
    #[test] fn performance_regression_1000(){check_performance_catalog(1_000);}
    #[test] fn performance_regression_10000(){check_performance_catalog(10_000);}
    // Explicit benchmark, run in release mode and isolated from normal parallel tests.
    // No absolute timing assertions: machines, Docker and memory limits differ.
    #[test]
    #[ignore]
    fn performance_baseline(){
        use std::time::Instant;
        use std::hint::black_box;
        fn measure(mut f:impl FnMut())->(u128,u128){
            f(); // warmup not included
            let mut samples=Vec::with_capacity(7);
            for _ in 0..7{let start=Instant::now();f();samples.push(start.elapsed().as_micros());}
            samples.sort_unstable();(samples[3],samples[6])
        }
        fn emit(n:usize,phase:&str,m:(u128,u128)){
            println!("GALLERY_BENCH,{n},{phase},{},{}",m.0,m.1);
        }
        for n in [1_000usize,10_000]{
            let data=performance_fixture(n);
            let raw=serde_json::to_string(&data).unwrap();
            let c=catalog(data.clone(),Query::default());
            emit(n,"decode_and_catalog",measure(||{
                let input:Vec<Media>=serde_json::from_str(&raw).unwrap();
                black_box(catalog(input,Query::default()));
            }));
            emit(n,"search_name",measure(||{
                black_box(catalog(data.clone(),Query{text:"Media-00042.jpg".into(),..Default::default()}));
            }));
            emit(n,"sort_name",measure(||{
                black_box(catalog(data.clone(),Query{sort:"name".into(),..Default::default()}));
            }));
            emit(n,"header_json",measure(||{black_box(serde_json::to_string(&catalog_header(&c)).unwrap());}));
            emit(n,"all_pages_json",measure(||{
                let mut offset=0;
                while offset<n{let p=catalog_page(&c,offset,MAX_CATALOG_PAGE).unwrap();black_box(serde_json::to_string(p).unwrap());offset+=p.len();}
            }));
            emit(n,"reconcile_10pct_changed",measure(||{
                let live=data.iter().enumerate().map(|(i,m)|IndexKey{uri:m.uri.clone(),generation:if i%10==0{11}else{10}}).collect();
                let missing=index_missing(live,data.clone()).unwrap();assert_eq!(missing.len(),n/10);black_box(missing);
            }));
            println!("GALLERY_SIZE,{n},input_json_bytes,{}",raw.len());
        }
        if let Ok(status)=std::fs::read_to_string("/proc/self/status"){
            if let Some(line)=status.lines().find(|l|l.starts_with("VmHWM:")){
                if let Some(kib)=line.split_whitespace().nth(1){println!("GALLERY_PEAK_RSS_KIB,{kib}");}
            }
        }
    }

    #[test] fn synthetic_large_catalog() {
        let data:Vec<_>=(0..10_000).map(|i|Media{
            uri:format!("content://media/external/images/{i}"),
            name:format!("Photo-{i:05}.jpg"),album:format!("Album-{}",i%10),
            album_id:format!("primary|{}",i%10),volume:"primary".into(),
            mime:"image/jpeg".into(),modified:i as i64,taken:0,month:String::new(),relative_path:String::new(),size:-1,generation:-1,added:-1
        }).collect();
        let c=catalog(data.clone(),Query{sort:"name".into(),..Default::default()});
        assert_eq!(c.items.len(),10_000);
        assert_eq!(c.albums.len(),10);
        assert_eq!(c.items[0].name,"Photo-00000.jpg");
        let filtered=catalog(data,Query{album:"primary|3".into(),..Default::default()});
        assert_eq!(filtered.items.len(),1_000);
        assert_eq!(filtered.items[0].modified,9993);
        assert_eq!(filtered.albums.iter().map(|a|a.count).sum::<usize>(),10_000);
    }
    #[test] fn album_cover_is_latest_and_global() {
        let c=catalog(sample(),Query{kind:"image".into(),..Default::default()});
        let a=c.albums.iter().find(|a|a.name=="Cámara").unwrap();
        assert_eq!(a.count,2);assert_eq!(a.cover_modified,3);assert!(a.cover_uri.ends_with("/2"));
    }
    #[test] fn albums_only_returns_no_media_rows() {
        let c=catalog(sample(),Query{albums_only:true,..Default::default()});
        assert!(c.items.is_empty());assert_eq!(c.albums.len(),2);
    }
    #[test] fn capture_date_precedes_modified_fallback() {
        let mut a=item(1,"A","X","image/jpeg",100);a.taken=1_000;a.month="1970-01".into();
        let b=item(2,"B","X","image/jpeg",2);
        assert_eq!(catalog(vec![a.clone(),b.clone()],Query::default()).items[0].name,"B");
        let c=catalog(vec![a,b],Query{sort:"oldest".into(),..Default::default()});
        assert_eq!(c.items[0].name,"A");assert_eq!(c.items[0].month,"1970-01");
    }
    #[test] fn name_sort() { assert_eq!(catalog(sample(),Query{sort:"name".into(),..Default::default()}).items[0].name,"Captura.png"); }
}
