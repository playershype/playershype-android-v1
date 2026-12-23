package com.playershype.shared;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.IOException;
public class PublicationGateTest {
 @Test public void onlyJsonRoutes()throws Exception {
  for(String target:new String[]{"app","dashboard","both"})PublicationGate.validateRoute("application/json",target);
  assertThrows(IOException.class,()->PublicationGate.validateRoute("text/html","app"));
  assertThrows(IOException.class,()->PublicationGate.validateRoute("application/json","live"));
 }
 @Test public void lockCannotBeReleasedByOtherTransfer(){
  assertTrue(PublicationGate.acquire("one"));
  try{assertFalse(PublicationGate.acquire("two"));PublicationGate.release("two");assertTrue(PublicationGate.busy());}
  finally{PublicationGate.release("one");}
  assertFalse(PublicationGate.busy());
 }
 @Test public void envelopeCannotCarryExtraFields()throws Exception{
  String hash="a".repeat(64);
  String envelope="{\"schemaVersion\":1,\"revision\":\"r1\",\"sha256\":\""+hash+"\",\"encoding\":\"gzip-base64\",\"data\":\"AA==\"}";
  PublicationGate.verifyEnvelope(envelope,"r1",hash);
  assertThrows(IOException.class,()->PublicationGate.verifyEnvelope(envelope.replace("AA==","AA==\",\"extra\":\"value"),"r1",hash));
 }
 @Test public void onlySingleEnvelope()throws Exception{
  String t="<head></head>", h="<head><script id=\"phPublishedConfig\" type=\"application/json\">{}</script></head>";
  PublicationGate.verifyTemplate(t,h);
  assertThrows(IOException.class,()->PublicationGate.verifyTemplate(t,h.replace("{}", "{}<script>")));
  assertThrows(IOException.class,()->PublicationGate.verifyTemplate(t,h+"<script>"));
 }
}
