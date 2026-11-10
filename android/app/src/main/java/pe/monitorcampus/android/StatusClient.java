package pe.monitorcampus.android;
import java.net.HttpURLConnection;
import java.net.URI;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import com.google.gson.Gson;
import pe.monitorcampus.contracts.ApiStatus;
public final class StatusClient {
    public static URI statusUri(String base) {
        URI uri=URI.create(base);
        if (uri.getHost()==null || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null || !"/".equals(uri.getPath()))
            throw new IllegalArgumentException("Use a fixed origin with a trailing slash");
        boolean local="10.0.2.2".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
        if (!"https".equals(uri.getScheme()) && !(local && "http".equals(uri.getScheme())))
            throw new IllegalArgumentException("HTTPS required except local debug origins");
        return uri.resolve("api/v1/status");
    }
    public ApiStatus read(String base) throws java.io.IOException {
        HttpURLConnection connection=(HttpURLConnection)statusUri(base).toURL().openConnection();
        connection.setInstanceFollowRedirects(false); connection.setConnectTimeout(5000); connection.setReadTimeout(5000);
        try {
            if (connection.getResponseCode()!=200) throw new java.io.IOException("Backend status unavailable");
            try (var reader=new InputStreamReader(connection.getInputStream(),StandardCharsets.UTF_8)) {
                ApiStatus result=new Gson().fromJson(reader,ApiStatus.class);
                if (result==null || !"PREPARATION".equals(result.getStage())) throw new java.io.IOException("Unexpected backend contract");
                return result;
            }
        } finally { connection.disconnect(); }
    }
}
