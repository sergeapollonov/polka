"""Builds lib/jsch.jar from a checkout of mwiede/jsch: python3 lib/make_jsch.py /path/to/jsch
dx cannot translate lambdas and Android has no LambdaMetafactory, so they are written out. The package is renamed: some phones carry an old JSch in their own firmware, which would win over ours."""
import sys,os,re,shutil,subprocess
src=sys.argv[1]; w='/tmp/jbuild'; shutil.rmtree(w,ignore_errors=True); shutil.copytree(src+'/src/main/java',w+'/s'); shutil.copytree(src+'/src/main/java-templates',w+'/s',dirs_exist_ok=True); d=w+'/s/com/jcraft/jsch/'
shutil.rmtree(d+'bc')
for f in 'Log4j2Logger Slf4jLogger PageantConnector PageantFFMConnector JUnixSocketFactory'.split(): os.path.exists(d+f+'.java') and os.remove(d+f+'.java')
def ed(f,*p):
    s=open(d+f+'.java',encoding='utf-8').read()
    for a,b in p:
        n=len(re.findall(a,s)); assert n,(f,a); s=re.sub(a,lambda m:m.expand(b) if '\\' in b else b,s)
    open(d+f+'.java','w',encoding='utf-8').write(s)
R=lambda c,x:'new Runnable() { public void run() { '+x+'; } }'
for f in ('ChannelDirectTCPIP','ChannelExec','ChannelShell','ChannelSubsystem','PortWatcher'): ed(f,('this::run',R(f,f+'.this.run()')))
ed('Session',('this::run',R('',"Session.this.run()")),('Thread::new','new ThreadFactory() { public Thread newThread(Runnable r) { return new Thread(r); } }'),(r'Thread tmp = getThreadFactory\(\)\.newThread\((channel|pw)::run\)',r'final Object run_ = \1; Thread tmp = getThreadFactory().newThread(new Runnable() { public void run() { if (run_ instanceof Channel) ((Channel) run_).run(); else ((PortWatcher) run_).run(); } })'))
ed('KeyPairECDSA',(r'Arrays\.stream\(names\)[^;]*;','{"ecdsa-sha2-nistp256", "ecdsa-sha2-nistp384", "ecdsa-sha2-nistp521"};'))
s=open(d+'SignatureWrapper.java').read(); s=re.sub(r'\(byte\[\]\[\] args\) -> generateValidator\("\w+", \d\)','new PubKeyParameterValidator() { public void validatePublicKeyParameter(byte[]... args) { } }',s); s=re.sub(r'\(byte\[\]\[\] args\) -> (\(\(\w+\) this\.signature\)\.setPubKey\([^;]*\));',lambda m:'new PubKeySetter() { public void setPubKey(byte[]... args) throws Exception { '+m.group(1).replace('this.signature','signature')+'; } };',s)
s=re.sub(r'return \(byte\[\]\[\] params\) -> \{(.*?)\n    \};',r'return new PubKeyParameterValidator() { public void validatePublicKeyParameter(byte[]... params) throws Exception {\1\n    } };',s,flags=re.S); open(d+'SignatureWrapper.java','w').write(s)
s=open(d+'OpenSshCertificateUtil.java').read()
i=s.index('    boolean matchingCARevoked ='); j=s.index('    if (matchingCARevoked)',i); s=s[:i]+'    boolean matchingCARevoked = isCaKeyRevokedForHost(repository, host, caPublicKey) || signedBy_(repository, host, caPublicKey, true);\n'+s[j:]
i=s.index('    return getTrustedCAs(repository).stream()'); j=s.index('        });\n',i)+12; s=s[:i]+'    return signedBy_(repository, host, caPublicKey, false);\n'+s[j:]
s=re.sub(r': Arrays\.stream\(hostKeys\)\.filter\(OpenSshCertificateUtil::(\w+)\)\s*\.collect\(Collectors\.toSet\(\)\);',lambda m:': pick_(hostKeys, '+str('Revoked' in m.group(1)).lower()+');',s)
s=re.sub(r'return getRevokedKeys\(knownHosts\)\.stream\(\)\.filter\(Objects::nonNull\)(\s*\.filter\(revokedKey -> isRevokedEntryForHost\(revokedKey, host\)\))?\s*\.map\(revokedKey -> revokedKey\.key\)\.filter\(Objects::nonNull\)\s*\.anyMatch\(revokedKeyBytes -> Util\.arraysequals\(revokedKeyBytes, (\w+)\)\);',lambda m:'return revoked_(knownHosts, '+('host' if m.group(1) else 'null')+', '+m.group(2)+');',s)
k=s.rindex('}'); s=s[:k]+'''
  private static Set<HostKey> pick_(HostKey[] l, boolean revoked) {
    Set<HostKey> r = new HashSet<>();
    for (HostKey k : l) if (revoked ? isMarkedRevoked(k) : isKnownHostCaPublicKeyEntry(k)) r.add(k);
    return r;
  }
  private static boolean signedBy_(HostKeyRepository repository, String host, byte[] ca, boolean revoked) {
    for (HostKey k : getTrustedCAs(repository)) if (k != null && hasBeenRevoked(repository, k) == revoked && k.key != null && k.isWildcardMatched(host) && Util.arraysequals(k.key, ca)) return true;
    return false;
  }
  private static boolean revoked_(HostKeyRepository knownHosts, String host, byte[] key) {
    for (HostKey k : getRevokedKeys(knownHosts)) if (k != null && k.key != null && (host == null || isRevokedEntryForHost(k, host)) && Util.arraysequals(k.key, key)) return true;
    return false;
  }
}
'''; open(d+'OpenSshCertificateUtil.java','w').write(s)
os.makedirs(w+'/s/ru/polka'); shutil.move(w+'/s/com/jcraft/jsch',w+'/s/ru/polka/jsch'); shutil.rmtree(w+'/s/com'); d=w+'/s/ru/polka/jsch/'
for p,_,fs in os.walk(w+'/s'):
    for f in fs:
        if f.endswith('.java'): x=p+'/'+f; s=open(x,encoding='utf-8').read().replace('com.jcraft.jsch','ru.polka.jsch'); s=re.sub(r'\$\{[^}]*\}','2.28.10',s) if f=='Version.java' else s; open(x,'w',encoding='utf-8').write(s)
j='JSch DHGEX256 DHG14256 DHG16 DHG18 DHEC256 DHEC384 DHEC521 DH25519 CipherNone UserAuthNone UserAuthPassword UserAuthKeyboardInteractive UserAuthPublicKey'.split(); c='ECDHN DH SignatureECDSA256 SignatureECDSA384 SignatureECDSA521 SignatureRSA SignatureRSASHA256 SignatureRSASHA512 HMACSHA1 HMACSHA256 HMACSHA512 HMACSHA1ETM HMACSHA256ETM HMACSHA512ETM SHA1 SHA256 SHA384 SHA512 MD5 Random AES128GCM AES256GCM AES128CTR AES192CTR AES256CTR KeyPairGenECDSA KeyPairGenRSA'.split()
os.makedirs(w+'/c'); subprocess.run(['javac','-nowarn','-Xlint:-options','--release','8','-encoding','UTF-8','-sourcepath',w+'/s','-d',w+'/c']+[d+x+'.java' for x in j]+[d+'jce/'+x+'.java' for x in c],check=True)
subprocess.run(['jar','cf',os.path.dirname(os.path.abspath(__file__))+'/jsch.jar','-C',w+'/c','ru'],check=True)
