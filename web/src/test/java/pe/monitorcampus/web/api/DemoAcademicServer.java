package pe.monitorcampus.web.api;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import pe.monitorcampus.client.*;

/** DEMO ONLY. Test-source fixture server, not Spring Security/JWT authentication or Oracle.
 * Its opaque random fixture tokens have no validity outside this server. Never packaged in the app.
 */
public final class DemoAcademicServer implements AutoCloseable {
    private final HttpServer server;
    private final Map<String,String> fixtureTokens=new ConcurrentHashMap<>();
    public final List<String> paths=new CopyOnWriteArrayList<>();
    public volatile int nextStatus;
    public volatile String nextBody;
    public volatile String lastIdentifier,lastPassword;
    public volatile long nextDelayMillis;
    public DemoAcademicServer() throws java.io.IOException { this(0); }
    public DemoAcademicServer(int port) throws java.io.IOException {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",port),0);
        server.createContext("/",exchange->{
            try {
                String path=exchange.getRequestURI().getPath();paths.add(path);
                long delay=nextDelayMillis;nextDelayMillis=0;if(delay>0)Thread.sleep(delay);
                int status=nextStatus;nextStatus=0;String override=nextBody;nextBody=null;
                JsonElement response=null;
                if(status==0 && path.equals("/api/v1/auth/login") && exchange.getRequestMethod().equals("POST")) {
                    var request=JsonParser.parseString(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
                    lastIdentifier=request.get("identificador").getAsString();lastPassword=request.get("password").getAsString();
                    if(!request.keySet().equals(Set.of("identificador","password","recordarme")) || request.get("recordarme").getAsBoolean())status=400;
                    else if(!List.of("synthetic.student","synthetic.teacher").contains(lastIdentifier) || "wrong".equals(lastPassword))status=401;
                    else {
                        String role=lastIdentifier.endsWith("teacher")?"profesor":"estudiante";
                        String token=UUID.randomUUID().toString();fixtureTokens.put(token,role);
                        var result=new JsonObject();result.addProperty("access_token",token);result.addProperty("token_type","bearer");
                        result.addProperty("expires_in",300);result.addProperty("rol",role);response=result;status=200;
                    }
                } else if(status==0) {
                    String authorization=exchange.getRequestHeaders().getFirst("Authorization");
                    String role=authorization!=null && authorization.startsWith("Bearer ")?fixtureTokens.get(authorization.substring(7)):null;
                    if(role==null)status=401;
                    else {
                        var query=new HashMap<String,String>();String raw=exchange.getRequestURI().getRawQuery();
                        if(raw!=null)for(String pair:raw.split("&")){String[] parts=pair.split("=",2);query.put(parts[0],parts[1]);}
                        long after=Long.parseLong(query.getOrDefault("afterId","0"));int limit=Integer.parseInt(query.getOrDefault("limit","20"));
                        if(limit<1 || limit>100 || after<0 || !exchange.getRequestMethod().equals("GET"))status=400;
                        else if(path.equals("/api/v1/me/cursos")) {
                            var a=JsonParser.parseString("{\"id\":11,\"codigo\":\"SYN-11\",\"nombre\":\"Curso sintetico A\",\"activo\":true}").getAsJsonObject();
                            var b=JsonParser.parseString("{\"id\":12,\"codigo\":\"SYN-12\",\"nombre\":\"Curso sintetico B\",\"activo\":false}").getAsJsonObject();
                            var rows=new ArrayList<JsonObject>();
                            for(var item:List.of(a,b))if(!query.containsKey("activo") || item.get("activo").getAsBoolean()==Boolean.parseBoolean(query.get("activo")))rows.add(item);
                            response=page(rows,after,limit);status=200;
                        } else {
                            boolean own=path.startsWith("/api/v1/me/cursos/11/") && role.equals("estudiante");
                            boolean teacher=path.startsWith("/api/v1/cursos/11/estudiantes/71/") && role.equals("profesor");
                            if(!(own || teacher))status=403;
                            else if(path.endsWith("/notas")) {
                                // ID 2 is unpublished in this synthetic fixture and absent BEFORE page selection.
                                response=page(List.of(JsonParser.parseString("{\"id\":1,\"evaluacionId\":21,\"nota\":null}").getAsJsonObject(),
                                    JsonParser.parseString("{\"id\":3,\"evaluacionId\":23,\"nota\":15.50}").getAsJsonObject()),after,limit);status=200;
                            } else if(path.endsWith("/asistencias")) {
                                response=page(List.of(JsonParser.parseString("{\"id\":1,\"sesionId\":31,\"estado\":\"TARDE\"}").getAsJsonObject(),
                                    JsonParser.parseString("{\"id\":2,\"sesionId\":32,\"estado\":\"TARDANZA\"}").getAsJsonObject()),after,limit);status=200;
                            } else status=404;
                        }
                    }
                }
                if(response==null) {var error=new JsonObject();error.addProperty("detail","DEMO: respuesta sintetica de prueba.");response=error;}
                byte[] bytes=(override==null?response.toString():override).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type","application/json; charset=UTF-8");
                exchange.getResponseHeaders().set("X-Campus-Test-Source","DEMO");exchange.getResponseHeaders().set("Cache-Control","no-store");
                if(status==429)exchange.getResponseHeaders().set("Retry-After","3");
                if(status==302)exchange.getResponseHeaders().set("Location","https://example.invalid/");
                if(Boolean.getBoolean("campus.demo.trace-paths"))System.out.println("CAMPUS_DEMO_HTTP "+exchange.getRequestMethod()+" "+path+" "+status);
                exchange.sendResponseHeaders(status,bytes.length);
                try(var output=exchange.getResponseBody()){output.write(bytes);}
            } catch(Exception invalid){try{exchange.sendResponseHeaders(400,-1);}catch(Exception ignored){}}
            finally{exchange.close();}
        });
        server.start();
    }
    private static JsonObject page(List<JsonObject> source,long after,int limit) {
        var selected=source.stream().filter(row->row.get("id").getAsLong()>after).toList();
        var items=new JsonArray();selected.stream().limit(limit).forEach(items::add);
        boolean next=selected.size()>limit;var result=new JsonObject();result.add("items",items);result.addProperty("limit",limit);
        result.addProperty("hasNext",next);result.add("nextAfterId",next?items.get(items.size()-1).getAsJsonObject().get("id"):JsonNull.INSTANCE);return result;
    }
    public String origin(){return "http://127.0.0.1:"+server.getAddress().getPort()+"/";}
    public AcademicApiClient client(){return new AcademicApiClient(new UrlConnectionAcademicTransport(origin(),UrlConnectionAcademicTransport.Mode.LOCAL_TEST_ONLY),new AcademicSession());}
    public I1AcademicHttpClient webClient(){return new I1AcademicHttpClient(client());}
    /** Standalone loopback fixture endpoint for emulator/adb reverse. TEST classpath only. */
    public static void main(String[] args)throws Exception {
        int port=args.length==0?8080:Integer.parseInt(args[0]);
        if(args.length>1 || port<1 || port>65535)throw new IllegalArgumentException("Supply one local test port");
        try(var fixture=new DemoAcademicServer(port)){
            Runtime.getRuntime().addShutdownHook(new Thread(fixture::close));
            System.out.println("CAMPUS_DEMO_ONLY "+fixture.origin()+" - SYNTHETIC FIXTURES ONLY; NEVER USE REAL CREDENTIALS");
            Thread.currentThread().join();
        }
    }
    @Override public void close(){server.stop(0);fixtureTokens.clear();lastPassword=null;}
}
