package io.github.awidesky.liivQuizCrawler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

public class HTML {
	
	private static Charset htmlCharset = StandardCharsets.UTF_8;
	
	public static String[] getText(String url) {
		return openURLconnection(url, s -> s.toArray(String[]::new));
	}
	public static <T> List<T> getTextFilter(String url, Function<String, T> map) {
		return openURLconnection(url, s -> s.map(map).filter(Objects::nonNull).toList());
	}
	public static <T> Optional<T> getTextFilterFirstOptional(String url, Function<String, T> map) {
		return openURLconnection(url, s -> s.map(map).filter(Objects::nonNull).findFirst());
	}
	public static <T> T getTextFilterFirst(String url, Function<String, T> map) {
		return getTextFilterFirstOptional(url, map).orElse(null);
	}
	public static String[] getTextUntilFind(String url, String str) {
		return openURLconnection(url, l -> l.takeWhile(s -> !s.contains(str)).toArray(String[]::new));
	}
	
	public static String encodeURL(String link) {
		return URLDecoder.decode(link, StandardCharsets.UTF_8);
	}

	
	private static <T> T openURLconnection(String url, Function<Stream<String>, T> f) {
		URLConnection conn;
		try {
			conn = new URL(url).openConnection();
			conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36");
			conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
			conn.setRequestProperty("Accept-Language", "ko-KR,ko;q=0.9,en;q=0.8");
			conn.setConnectTimeout(10_000);
			conn.setReadTimeout(10_000);
		} catch (IOException e) {
			StringWriter sw = new StringWriter();
			e.printStackTrace(new PrintWriter(sw));
			Main.println(sw.toString());
			return null;
		}
		try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), htmlCharset))) {
			return f.apply(br.lines());
		} catch (IOException e) {
			StringWriter sw = new StringWriter();
			e.printStackTrace(new PrintWriter(sw));
			Main.println(sw.toString());
			return null;
		}
	}
}
