package io.github.awidesky.liivQuizCrawler.siteCrawlers;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import io.github.awidesky.liivQuizCrawler.HTML;
import io.github.awidesky.liivQuizCrawler.Main;

public class Tipistip {

	private static final String listLink = "https://www.tipistip.com/bbs/board.php?bo_table=quiz&page=" ;
	private static final String today = Main.getDate("(M월 d일)");
	private static final Map<String, String[]> listCache = new HashMap<>(); // list pages, reused across quizzes in one run
	
	public static String getClimateQuizAnswer() {
		return getQuiz("기타퀴즈] 경기도 기후행동 기회소득 오늘의퀴즈");
	}
	public static String getHanaQuizAnswer() {
		return getQuiz("기타퀴즈] 하나원큐 (오른쪽 하단 메뉴 &gt; 이벤트/스포츠 &gt; 하나원큐 축구Play &gt; 퀴즈HANA)");
	}
	public static String getKBQuizAnswer() {
		return getQuiz("KB 스타뱅킹] 스타퀴즈 (메뉴 &gt; 생활/혜택 &gt; 혜택 &gt; 이벤트)");
	}
	public static String getKBPayQuizAnswer() {
		return getQuiz("리브메이트 퀴즈] 오늘의 퀴즈 (KB Pay 앱으로 통합)");
	}
	public static String getSOLQuizAnswer() {
		return getQuiz("신한페이판 출석퀴즈] 신한 슈퍼 SOL 출석퀴즈 ");
	}
	public static String getSOLBaseballQuizAnswer() {
		return getQuiz("신한 쏠야구퀴즈] 오늘의 문제 (신한쏠 앱 &gt; 혜택 &gt; 야구 오늘의 Quiz)");
	}

	private static String getQuiz(String title) {
		Pattern linkPattern = Pattern.compile(".*<a href=\\\"(.*?)\\\">.*");
		String link = IntStream.range(1, 5).mapToObj(i -> listLink + i)
				.map(li -> {
					String arr[] = listCache.computeIfAbsent(li, HTML::getText);
					if(arr == null) return null;
					for(int i = 0; i < arr.length; i++) {
						if(arr[i].contains(title)) {
							String s = arr[i-1].replace("&amp;", "&");
							Main.debug("Found title : " + arr[i].replace("</a>", "").strip());
							Main.debug("Line before : " + arr[i-1].strip());
							Matcher m = linkPattern.matcher(s);
							if(m.find()) {
								return m.group(1);
							} else {
								Main.println("Found \"" + title + "\" but no link in : " + li);
							}
						}
					}
					Main.debug("Cannot find title \"" + title + "\" from : " + li);
					return null;
				})
				.filter(Objects::nonNull).findFirst().orElse(null);
		if(link == null) Main.println("Cannot find \"" + title + "\" in " + listLink + "1~4");
		String ret = null;
		
		
		if(link != null) {
			String[] html = HTML.getText(link);
			if(html == null) return null;
			Pattern p = Pattern.compile("<title>(.*?)</title>");
			String t = Arrays.stream(html).map(p::matcher).filter(Matcher::find).map(m -> m.group(1)).findFirst().orElse(null);
			Main.println(t + " : " + HTML.decodeURL(link));
			Main.debug("Raw url : " + link);
			if(t == null) {
				Main.println("Cannot load title of : " + link);
				return null;
			}
			if(!t.contains(today)) {
				Main.println("!!!Wrong Title!!! : " + t);
				Main.println("!!!Should contain : " + today);
				return null;
			}
			ret = getQuizAnswer(link, html);
		}
		Main.println(title + " : " + ret);
		return Main.fixString(ret);
		
	}
	
	private static String getQuizAnswer(String link, String[] html) {
		Main.debug("HTML for quiz loaded, lines : " + html.length + ", approx bytes : " + Arrays.stream(html).parallel().mapToInt(s -> s.length() * 2).sum());
		
		Pattern startPattern = Pattern.compile("\\Q<!-- 본문 내용 시작 { -->\\E");
		int i = 0;
		for(; i < html.length; i++) {
			Matcher tm = startPattern.matcher(html[i]);
			if(tm.find()) break;
		}
		if(i == html.length) { //Failed
			Main.println("Cannot find content start in : " + link);
			return null;
		}
		
		Pattern pattern = Pattern.compile("id=\"tqz_answer\">(.*?)<");
		for(int j = i; j < html.length; j++){
				Matcher matcher = pattern.matcher(html[j]);
				if(matcher.find()) {
					Main.debug("Found line : " + html[j].strip());
					return matcher.group(1).strip();
				}
		}
		
		Main.println("Cannot find tqz_answer in : " + link);
		for(int j = i; j < i + 5 && j < html.length; j++) {
				Main.debug("[" + j + "] " + html[j]);
				if(html[j].contains("본문 내용 끝")) break;
		}
		return null;
	}
}
