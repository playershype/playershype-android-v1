package com.playershype.shared;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class PublicationDiagnosticsTest {
 private static final String A="pub-2026-12-23T13-01-02-999Z-a", B="pub-2026-12-23T13-01-03-999Z-b";
 @Test public void localRecordIsBoundedAndDoesNotEchoInput()throws Exception{
  org.json.JSONObject row=PublicationDiagnostics.event("private input",PublicationDiagnostics.Stage.UPLOAD,"RUNNING",1,7,Long.MAX_VALUE);
  assertEquals("unknown",row.getString("target"));
  assertEquals(32L*1024*1024,row.getLong("packageBytes"));
  assertFalse(row.toString().contains("private input"));
  assertEquals("",PublicationDiagnostics.revision("arbitrary-private-value"));
 }
 @Test public void networkErrorsUseOnlyFixedCodes(){
  assertEquals("READ_TIMEOUT",PublicationDiagnostics.readFailure(new java.net.SocketTimeoutException("private")));
  assertEquals("READ_TLS",PublicationDiagnostics.readFailure(new javax.net.ssl.SSLException("private")));
  assertEquals("READ_TOO_LARGE",PublicationDiagnostics.readFailure(new java.io.IOException("File too large")));
  assertEquals("READ_INVALID",PublicationDiagnostics.readFailure(new java.io.IOException("READ_INVALID")));
  assertEquals("READ_NETWORK",PublicationDiagnostics.readFailure(new java.io.IOException("private")));
 }
 @Test public void relationships()throws Exception{
  PublicationDiagnostics.Reading a=new PublicationDiagnostics.Reading(A,"1");
  assertEquals("SAME_REVISION_AND_BYTES",PublicationDiagnostics.relationship(a,new PublicationDiagnostics.Reading(A,"1")));
  assertEquals("SAME_REVISION_DIFFERENT_BYTES",PublicationDiagnostics.relationship(a,new PublicationDiagnostics.Reading(A,"2")));
  assertEquals("DIFFERENT_REVISIONS",PublicationDiagnostics.relationship(a,new PublicationDiagnostics.Reading(B,"2")));
  assertEquals("READ_INCOMPLETE",PublicationDiagnostics.relationship(a,null));
  assertEquals("REVISION_UNKNOWN",PublicationDiagnostics.relationship(a,new PublicationDiagnostics.Reading("legacy","2")));
  assertEquals("BASE_UNKNOWN",a.json("").getString("state"));
  assertEquals("REVISION_MATCH",a.json(A).getString("state"));
  assertEquals("REVISION_DIFFERS",a.json(B).getString("state"));
 }
 @Test public void ambiguousRefNeverReportedAsFailureBeforeWrite(){
  assertEquals("FAILED_BEFORE_REF",PublicationDiagnostics.outcome(PublicationDiagnostics.Stage.VERIFY_TREE,false));
  assertEquals("CONFIRMATION_PENDING",PublicationDiagnostics.outcome(PublicationDiagnostics.Stage.UPDATE_REF,false));
  assertEquals("CONFIRMATION_PENDING",PublicationDiagnostics.outcome(PublicationDiagnostics.Stage.CONFIRM_REF,false));
  assertEquals("COMMIT_CONFIRMED",PublicationDiagnostics.outcome(PublicationDiagnostics.Stage.CONFIRMED,true));
 }
 @Test public void realPublisherStagesAndConflict()throws Exception{
  AtomicGitPublisherTest.FakeApi api=new AtomicGitPublisherTest.FakeApi();
  List<PublicationDiagnostics.Stage> stages=new ArrayList<>();
  new AtomicGitPublisher(api,"main",AtomicGitPublisherTest.TEMPLATE,stages::add).publish(AtomicGitPublisherTest.bundle("both",api));
  assertEquals(Arrays.asList(PublicationDiagnostics.Stage.VALIDATE,PublicationDiagnostics.Stage.CHECK_BASE,PublicationDiagnostics.Stage.UPLOAD,PublicationDiagnostics.Stage.VERIFY_TREE,PublicationDiagnostics.Stage.UPDATE_REF,PublicationDiagnostics.Stage.CONFIRM_REF,PublicationDiagnostics.Stage.CONFIRMED),stages);
  api=new AtomicGitPublisherTest.FakeApi();api.conflict=true;
  stages.clear();
  try{new AtomicGitPublisher(api,"main",AtomicGitPublisherTest.TEMPLATE,stages::add).publish(AtomicGitPublisherTest.bundle("both",api));fail("conflict accepted");}catch(java.io.IOException expected){}
  assertEquals(PublicationDiagnostics.Stage.CONFIRM_REF,stages.get(stages.size()-1));
 }
}
