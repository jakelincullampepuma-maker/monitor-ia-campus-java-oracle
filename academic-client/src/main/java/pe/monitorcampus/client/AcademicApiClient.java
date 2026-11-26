package pe.monitorcampus.client;

import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.*;

/** Approved-shape v1 consumer. No academic actor ID is accepted on own reads. No synthetic fallback. */
public final class AcademicApiClient {
    public record Course(long id, String codigo, String nombre, boolean activo) {}
    public record Grade(long id, long evaluacionId, BigDecimal nota) {}
    public enum AttendanceState { PRESENTE, TARDANZA, AUSENTE, TARDE }
    public record Attendance(long id, long sesionId, AttendanceState estado) {}
    public record Page<T>(List<T> items, int limit, boolean hasNext, Long nextAfterId) {
        public Page { items = Collections.unmodifiableList(new ArrayList<>(items)); }
    }
    private final AcademicTransport transport;
    private final AcademicSession session;
    public AcademicApiClient(AcademicTransport transport, AcademicSession session) {
        this.transport = Objects.requireNonNull(transport); this.session = Objects.requireNonNull(session);
    }
    public AcademicSession session() { return session; }
    public void login(String identifier, String password) {
        long attempt=session.beginLogin(); AcademicInput.login(identifier, password);
        var body = new JsonObject(); body.addProperty("identificador", identifier);
        body.addProperty("password", password); body.addProperty("recordarme", false);
        var payload=call("POST", "api/v1/auth/login", body.toString(), false);
        var result = object(payload.json());
        exact(result, "access_token", "token_type", "expires_in", "rol");
        long seconds=integer(result,"expires_in");if(seconds<1 || seconds>300)throw new AcademicFailure(502);
        session.installIfCurrent(attempt,text(result,"access_token"), text(result,"token_type"), (int)seconds, text(result,"rol"),payload.demo());
    }
    public Page<Course> courses(long afterId, int limit, Boolean active) {
        String path = "api/v1/me/cursos" + query(afterId,limit) + (active == null ? "" : "&activo=" + active);
        return page(call("GET",path,null,true).json(),afterId,limit, item -> {
            exact(item,"id","codigo","nombre","activo");
            return new Course(positive(item,"id"), text(item,"codigo"), text(item,"nombre"),bool(item,"activo"));
        }, Course::id);
    }
    public Page<Grade> ownGrades(long course, long after, int limit) { return grades(own(course,"notas"),after,limit); }
    public Page<Attendance> ownAttendance(long course, long after, int limit) { return attendance(own(course,"asistencias"),after,limit); }
    public Page<Grade> studentGrades(long course, long studentUserId, long after, int limit) { return grades(target(course,studentUserId,"notas"),after,limit); }
    public Page<Attendance> studentAttendance(long course, long studentUserId, long after, int limit) { return attendance(target(course,studentUserId,"asistencias"),after,limit); }
    private Page<Grade> grades(String path,long after,int limit) {
        return page(call("GET",path+query(after,limit),null,true).json(),after,limit,item -> {
            exact(item,"id","evaluacionId","nota"); BigDecimal grade = null;
            if (!item.get("nota").isJsonNull()) {
                grade = number(item,"nota");
                if (grade.signum()<0 || grade.compareTo(BigDecimal.valueOf(20))>0 || grade.stripTrailingZeros().scale()>2) throw new AcademicFailure(502);
            }
            return new Grade(positive(item,"id"),positive(item,"evaluacionId"),grade);
        }, Grade::id);
    }
    private Page<Attendance> attendance(String path,long after,int limit) {
        return page(call("GET",path+query(after,limit),null,true).json(),after,limit,item -> {
            exact(item,"id","sesionId","estado");
            try { return new Attendance(positive(item,"id"),positive(item,"sesionId"),AttendanceState.valueOf(text(item,"estado"))); }
            catch (IllegalArgumentException invalid) { throw new AcademicFailure(502); }
        }, Attendance::id);
    }
    private record Payload(JsonElement json,boolean demo){}
    private Payload call(String method,String path,String body,boolean authenticated) {
        var credential=authenticated?session.credential():null;
        var response = transport.exchange(method,path,credential==null?null:credential.token(),body);
        if(response.status()>=300 && response.status()<400)throw new AcademicFailure(502);
        if (response.status()!=200) {
            if (response.status()==401 && credential!=null) session.clearIfCurrent(credential);
            Integer retry = null;
            if (response.status()==429 && response.retryAfter()!=null && response.retryAfter().matches("[0-9]{1,6}")) {
                int value = Integer.parseInt(response.retryAfter()); if(value>=1 && value<=86400) retry=value;
            }
            throw new AcademicFailure(response.status(),retry);
        }
        if(credential!=null && !session.current(credential))throw new AcademicFailure(401);
        if(credential!=null && response.demo()!=session.isDemoSource())throw new AcademicFailure(502);
        try (var reader = new JsonReader(new StringReader(response.body()))) {
            reader.setStrictness(Strictness.STRICT);
            var parsed = read(reader,0);
            if (reader.peek()!=JsonToken.END_DOCUMENT) throw new AcademicFailure(502);
            return new Payload(parsed,response.demo());
        } catch (AcademicFailure safe) { throw safe; }
        catch (Exception invalid) { throw new AcademicFailure(502); }
    }
    private static JsonElement read(JsonReader reader,int depth) throws java.io.IOException {
        if (depth>8) throw new AcademicFailure(502);
        return switch(reader.peek()) {
            case BEGIN_OBJECT -> {
                var value=new JsonObject(); reader.beginObject();
                while(reader.hasNext()) { String name=reader.nextName(); if(value.has(name))throw new AcademicFailure(502); value.add(name,read(reader,depth+1)); }
                reader.endObject(); yield value;
            }
            case BEGIN_ARRAY -> {
                var value=new JsonArray();reader.beginArray();
                while(reader.hasNext()){if(value.size()>=100)throw new AcademicFailure(502);value.add(read(reader,depth+1));}
                reader.endArray();yield value;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> new JsonPrimitive(new BigDecimal(reader.nextString()));
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> {reader.nextNull();yield JsonNull.INSTANCE;}
            default -> throw new AcademicFailure(502);
        };
    }
    private static <T> Page<T> page(JsonElement json,long after,int limit,java.util.function.Function<JsonObject,T> decode,java.util.function.ToLongFunction<T> id) {
        try {
            var result=object(json);exact(result,"items","limit","hasNext","nextAfterId");
            if (integer(result,"limit")!=limit || !result.get("items").isJsonArray() || result.getAsJsonArray("items").size()>limit) throw new AcademicFailure(502);
            var items=new ArrayList<T>();long previous=after;
            for (var element:result.getAsJsonArray("items")) {
                T item=decode.apply(object(element));long current=id.applyAsLong(item);
                if(current<=previous)throw new AcademicFailure(502);previous=current;items.add(item);
            }
            boolean next=bool(result,"hasNext");Long cursor=result.get("nextAfterId").isJsonNull()?null:positive(result,"nextAfterId");
            if(next && (items.isEmpty() || cursor==null || cursor!=previous) || !next && cursor!=null)throw new AcademicFailure(502);
            return new Page<>(items,limit,next,cursor);
        } catch(AcademicFailure safe){throw safe;}catch(RuntimeException invalid){throw new AcademicFailure(502);}
    }
    private static String query(long after,int limit) { if(after<0 || limit<1 || limit>100)throw new AcademicFailure(400);return "?afterId="+after+"&limit="+limit; }
    private static String own(long course,String resource) { if(course<1)throw new AcademicFailure(400);return "api/v1/me/cursos/"+course+"/"+resource; }
    private static String target(long course,long student,String resource) { if(course<1 || student<1)throw new AcademicFailure(400);return "api/v1/cursos/"+course+"/estudiantes/"+student+"/"+resource; }
    private static JsonObject object(JsonElement json) { if(json==null || !json.isJsonObject())throw new AcademicFailure(502);return json.getAsJsonObject(); }
    private static void exact(JsonObject value,String... fields) { if(!value.keySet().equals(new HashSet<>(Arrays.asList(fields))))throw new AcademicFailure(502); }
    private static String text(JsonObject value,String field) { var x=value.get(field);if(x==null || !x.isJsonPrimitive() || !x.getAsJsonPrimitive().isString() || x.getAsString().isEmpty())throw new AcademicFailure(502);return x.getAsString(); }
    private static boolean bool(JsonObject value,String field) { var x=value.get(field);if(x==null || !x.isJsonPrimitive() || !x.getAsJsonPrimitive().isBoolean())throw new AcademicFailure(502);return x.getAsBoolean(); }
    private static BigDecimal number(JsonObject value,String field) { var x=value.get(field);if(x==null || !x.isJsonPrimitive() || !x.getAsJsonPrimitive().isNumber())throw new AcademicFailure(502);return x.getAsBigDecimal(); }
    private static long integer(JsonObject value,String field) { try { return number(value,field).longValueExact(); } catch(ArithmeticException invalid){throw new AcademicFailure(502);} }
    private static long positive(JsonObject value,String field) { long number=integer(value,field);if(number<1)throw new AcademicFailure(502);return number; }
}
