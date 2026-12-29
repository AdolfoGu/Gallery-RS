package io.galleryrs.app;

public final class MediaIdentityTest {
    private static final String URI="content://media/external_primary/images/media/123";
    private static MediaIdentity id(String uri,String name,String mime,String path,String volume,long size,long modified,long generation){
        return new MediaIdentity(uri,name,mime,path,volume,size,modified,generation);
    }
    private static void check(boolean value){if(!value)throw new AssertionError("Identity regression");}
    public static void main(String[] args){
        MediaIdentity original=id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",2147483648L,42,77);
        check(original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",2147483648L,42,77)));
        check(!original.matches(id(URI+"4","a.jpg","image/jpeg","DCIM/","external_primary",2147483648L,42,77)));
        check(!original.matches(id(URI,"b.jpg","image/jpeg","DCIM/","external_primary",2147483648L,42,77)));
        check(!original.matches(id(URI,"a.jpg","image/png","DCIM/","external_primary",2147483648L,42,77)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","Pictures/","external_primary",2147483648L,42,77)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_sd",2147483648L,42,77)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",2147483649L,42,77)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",2147483648L,43,77)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",2147483648L,42,78)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",-1,42,77)));
        check(!original.matches(id(URI,"a.jpg","image/jpeg","DCIM/","external_primary",2147483648L,42,-1)));
        check(!original.matches(null));
        check(id(URI,"a.jpg","image/jpeg",null,"external_primary",1,1,-1).matches(id(URI,"a.jpg","image/jpeg","","external_primary",1,1,-1)));
        System.out.println("MediaIdentity: 13 checks passed");
    }
}
