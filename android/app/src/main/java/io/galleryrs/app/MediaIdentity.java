package io.galleryrs.app;

import java.util.Objects;

/** Identity snapshot, not an authorization grant. Unknown size/generation never match known values. */
final class MediaIdentity {
    final String uri,name,mime,path,volume;
    final long size,modified,generation;
    MediaIdentity(String uri,String name,String mime,String path,String volume,long size,long modified,long generation){
        this.uri=uri;this.name=name;this.mime=mime;this.path=path==null?"":path;this.volume=volume;
        this.size=size;this.modified=modified;this.generation=generation;
    }
    boolean matches(MediaIdentity other){
        return other!=null&&Objects.equals(uri,other.uri)&&Objects.equals(name,other.name)&&Objects.equals(mime,other.mime)
            &&Objects.equals(path,other.path)&&Objects.equals(volume,other.volume)&&size==other.size
            &&modified==other.modified&&generation==other.generation;
    }
}
