package netology;

import org.apache.http.NameValuePair;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/*
    Цель класса:
    - логику query в отдельном классе (не в Server);
    - создал удобные методы: getQueryParam(name), getQueryParams().
 */
public class Request {

    private final String method;
    private final String path;

    private final Map<String, List<String>> queryParams;

    public Request(String method,
                   String path,
                   List<NameValuePair> params) {

        this.method = method;
        this.path = path;

        this.queryParams = params.stream()
                .collect(Collectors.groupingBy(
                        NameValuePair::getName,
                        Collectors.mapping(
                                NameValuePair::getValue,
                                Collectors.toList()
                        )
                ));
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    // Возвращаем первое значение параметра
    public String getQueryParam(String name) {
        List<String> values = queryParams.get(name);
        if (values == null || values.isEmpty()) {
            return null;
        }
        return values.getFirst();
    }

    // Возвращаем все значения параметра
    public List<String> getQueryParams(String name) {
        return queryParams.getOrDefault(name, List.of());
    }

}
