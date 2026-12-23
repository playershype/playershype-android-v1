package com.playershype.shared;

import java.io.IOException;

/** Enforce the packaged template and one publication per process. */
final class PublicationGate {
  private static String owner;
  private static final String OPEN = "<script id=\"phPublishedConfig\" type=\"application/json\">";
  private static final String CLOSE = "</script>";
  static synchronized boolean acquire(String ticket) {
    if (ticket == null || owner != null) return false;
    owner = ticket; return true;
  }
  static synchronized void release(String ticket) {
    if (ticket != null && ticket.equals(owner)) owner = null;
  }
  static synchronized boolean busy() { return owner != null; }
  static void validateRoute(String mime, String target) throws IOException {
    if (!"application/json".equals(mime) || !("app".equals(target) || "dashboard".equals(target) || "both".equals(target)))
      throw new IOException("Only a validated publication bundle may be published");
  }
  static String verifyTemplate(String template, String html) throws IOException {
    int at = template.indexOf("</head>");
    if (at < 0 || template.indexOf("</head>", at + 7) >= 0 || template.contains(OPEN))
      throw new IOException("Plantilla local incompatible");
    String prefix = template.substring(0, at), suffix = template.substring(at);
    if (!html.startsWith(prefix) || !html.endsWith(suffix) || html.length() < template.length() + OPEN.length() + CLOSE.length())
      throw new IOException("HTML diferente de la plantilla autorizada");
    String envelope = html.substring(prefix.length(), html.length() - suffix.length());
    if (!envelope.startsWith(OPEN) || !envelope.endsWith(CLOSE)
        || envelope.substring(OPEN.length(), envelope.length() - CLOSE.length()).contains("<"))
      throw new IOException("Contenido HTML no autorizado");
    return envelope.substring(OPEN.length(),envelope.length()-CLOSE.length());
  }
  static void verifyEnvelope(String envelope,String revision,String hash)throws IOException {
    if(!revision.matches("[A-Za-z0-9._-]{1,96}")||!hash.matches("[0-9a-f]{64}"))throw new IOException("Identidad de publicación inválida");
    String prefix="{\"schemaVersion\":1,\"revision\":\""+revision+"\",\"sha256\":\""+hash+"\",\"encoding\":\"gzip-base64\",\"data\":\"";
    if(!envelope.startsWith(prefix)||!envelope.endsWith("\"}")||envelope.length()<=prefix.length()+2)throw new IOException("Sobre de publicación incompatible");
    for(int i=prefix.length();i<envelope.length()-2;i++){
      char c=envelope.charAt(i);
      if(!((c>='A'&&c<='Z')||(c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='+'||c=='/'||c=='='))throw new IOException("Sobre de publicación incompatible");
    }
  }
}
