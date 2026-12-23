package com.jayflyhigh.marquee.home;

import java.io.*;
import java.net.*;
import java.util.Locale;

/** Reject private/local destinations, non-HTTPS, credentials and unsafe redirects. */
final class NetworkSafety {
 static boolean syntax(String value){
  try{URI uri=new URI(value);String host=uri.getHost();if(host==null)return false;host=host.toLowerCase(Locale.ROOT);
   return "https".equalsIgnoreCase(uri.getScheme())&&uri.getRawUserInfo()==null&&(uri.getPort()==-1||uri.getPort()==443)&&host.contains(".")&&!host.endsWith(".local")&&!host.endsWith(".localhost")&&!host.endsWith(".internal")&&!host.matches("[0-9.]+")&&!host.contains(":");
  }catch(Exception e){return false;}
 }
 static void check(String value)throws IOException{
  if(!syntax(value))throw new IOException("Unsupported URL");
  String host=URI.create(value).getHost();for(InetAddress address:InetAddress.getAllByName(host)){
   byte[] b=address.getAddress();int first=b[0]&255,second=b[1]&255;
   if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isLinkLocalAddress()||address.isSiteLocalAddress()||address.isMulticastAddress()||(b.length==4&&(first==0||first==127||first>=224||(first==100&&second>=64&&second<=127)||(first==198&&(second==18||second==19))))||(b.length==16&&(first&254)==252))throw new IOException("Non-public destination");
  }
 }
 static byte[] download(String url,String agent,String accept,int limit,int timeout)throws IOException{
  for(int i=0;i<6;i++){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   check(url);HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(timeout);c.setReadTimeout(timeout);c.setRequestProperty("User-Agent",agent);c.setRequestProperty("Accept",accept);c.setRequestProperty("Accept-Language","en-US,en;q=0.9");
   try{int status=c.getResponseCode();if(status>=300&&status<400){String next=c.getHeaderField("Location");if(next==null)throw new IOException("Missing redirect");url=new URL(new URL(url),next).toString();continue;}
    if(status<200||status>=300)throw new IOException("HTTP "+status);
    if(c.getContentLengthLong()>limit)throw new IOException("Download too large");
    if(accept.startsWith("image/")){String type=c.getContentType();if(type!=null&&!type.toLowerCase(Locale.ROOT).startsWith("image/")&&!type.toLowerCase(Locale.ROOT).startsWith("application/octet-stream"))throw new IOException("Not an image");}
    try(InputStream input=c.getInputStream()){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=input.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(out.size()+n>limit)throw new IOException("Download too large");out.write(buf,0,n);}return out.toByteArray();}
   }finally{c.disconnect();}
  }throw new IOException("Too many redirects");
 }
}
