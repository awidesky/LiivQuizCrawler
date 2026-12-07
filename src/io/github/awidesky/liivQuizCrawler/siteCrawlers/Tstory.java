package io.github.awidesky.liivQuizCrawler.siteCrawlers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import io.github.awidesky.liivQuizCrawler.HTML;
import io.github.awidesky.liivQuizCrawler.Main;

public class Tstory {

	private static final String listLink = "https://bookshelf-journey.tistory.com/category?page=";
	private static final String today = Main.getDate("M월 d일");
	private static final Pattern CSV_URL_PATTERN = Pattern.compile("(?:const\\s+SHEET_URL\\s*=\\s*|sheetUrl\\s*:\\s*)\"([^\"]+)\"");

	public static String getClimateQuizAnswer() {
		return getQuiz("기후행동 기회소득", Tstory::articleAnswer);
	}
	public static String getHanaQuizAnswer() {
		return getQuiz("하나원큐 축구Play 퀴즈HANA", Tstory::articleAnswer);
	}
	public static String getKBQuizAnswer() {
		return getQuiz("KB 스타뱅킹 스타퀴즈", Tstory::articleAnswer);
	}
	public static String getKBPayQuizAnswer() {
		String ret = getQuiz("KB Pay 오늘의 퀴즈", Tstory::articleAnswer);
		if(ret == null && Main.isDebug()) printAllItems();
		if(("정답은 " + today + " 10:00시에 오픈합니다.").equals(ret)) {
			Main.println("Quiz answer not open yet!");
			ret = null;
		}
		return ret;
	}
	public static String getSOLQuizAnswer() {
		return getQuiz("SOL 출석 퀴즈", Tstory::articleAnswer);
	}
	public static String getSOLBaseballQuizAnswer() {
		return getQuiz("신한 슈퍼 SOL 야구/상식 쏠퀴즈", Tstory::articleAnswer);
	}
	
	public static void printAllItems() {
		Main.println("All items found in " + listLink);
		getQuizTitleMatchers(m -> true, m -> m.group() + "\n" + HTML.encodeURL(m.group(1)) + " : " + m.group(2))
				.forEach(Main::println);
		Main.println("List end");
	}

	private static Pattern linkPatten = Pattern.compile("\"item\":\\{\"@id\":\"(.*?)\",\"name\":\"(.*?)\\}");
	private static Stream<String> getQuizTitleMatchers(Predicate<Matcher> p, Function<Matcher, String> mapper) {
		return IntStream.range(1, 5).mapToObj(i -> HTML.getText(listLink + i)).filter(Objects::nonNull).flatMap(Arrays::stream).map(linkPatten::matcher)
				.map(m -> {
					List<String> l = new LinkedList<>();
					while(m.find()) {
						if(p.test(m)) {
							l.add(mapper.apply(m));
						}
					}
					return l;
				}).flatMap(List::stream);
	}
	private static String getQuiz(String title, Function<String[], String> finder) {
		String link = getQuizTitleMatchers(m -> m.group(2).contains(title), m -> m.group(1))
				.filter(Objects::nonNull).findFirst().orElseGet(() -> {
					Main.println("Cannot find article \"" + title + "\" in " + listLink + "1~4");
					return null;
				});
		String ret = null;
		
		if(link != null) {
			Pattern p = Pattern.compile("<title>(.*?)</title>");
			String t = HTML.getTextFilterFirst(link, s -> {
				Matcher m = p.matcher(s);
				if(m.find()) return m.group(1);
				else return null;
			});
			if(t != null) {
				Main.println(t + " : " + HTML.encodeURL(link));
			} else {
				Main.println("Failed to load title for : " + HTML.encodeURL(link));
			}
			Main.debug("Raw url : " + link);
			ret = getQuizAnswer(link, finder);
			if(ret != null) ret = ret.strip();
		}
		Main.println(title + " : " + ret);
		return Main.fixString(ret);

	}

	private static String getQuizAnswer(String link, Function<String[], String> finder) {
		String[] html = HTML.getText(link);
		if(html == null) {
			Main.println("Failed to load article : " + link);
			return null;
		}
		Main.debug("HTML for quiz loaded, lines : " + html.length + ", approx bytes : " + Arrays.stream(html).parallel().mapToInt(s -> s.length() * 2).sum());
		return finder.apply(html);
	}

	/**
	 * Answer from the article's static snapshot, checked by the snapshot's own data-verified-date.
	 * The CSV (live source) is already handled by {@link #check_quiz_CSV}.
	 */
	private static String articleAnswer(String[] html) {
		if(!isArticleVerifiedToday(html)) return null;

		/** id="dynamic-answer" element, falls back to JSON-LD acceptedAnswer in case the markup changes. */
		String page = String.join("\n", html);
		Matcher m = Pattern.compile("id=\"dynamic-answer\"[^>]*>\\s*(.*?)\\s*</(?:p|h3)>", Pattern.DOTALL).matcher(page);
		if (m.find()) {
			String val = m.group(1).replaceAll("<(.*?)>", "").strip();
			if (isValidAnswer(val)) return val;
			Main.debug("dynamic-answer is empty or pending : \"" + val + "\"");
		} else {
			Main.debug("Cannot find dynamic-answer, trying JSON-LD acceptedAnswer");
		}
		m = Pattern.compile("\"acceptedAnswer\"\\s*:\\s*\\{[^}]*?\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(page);
		if (m.find()) {
			String val = m.group(1).replace("\\\"", "\"").replace("\\/", "/").replace("\\\\", "\\").strip();
			if (isValidAnswer(val)) return val;
		}
		Main.println("Cannot find answer in article (dynamic-answer, acceptedAnswer)");
		return null;
	}
	private static boolean isValidAnswer(String val) {
		return !val.isEmpty() && !val.contains("확인하고 있습니다");
	}

	/** Date of the article's static snapshot. Only for {@link #articleAnswer}; the CSV has its own verified_date. */
	private static boolean isArticleVerifiedToday(String[] html) {
		String todayStr = Main.getDate("yyyy-MM-dd");
		Pattern p = Pattern.compile("id=\"dynamic-updated\"[^>]*data-verified-date=\"([^\"]*)\"");
		for (String line : html) {
			Matcher m = p.matcher(line);
			if (m.find()) {
				if (todayStr.equals(m.group(1))) return true;
				Main.println("Skip article - data-verified-date is \"%s\", not today(%s)".formatted(m.group(1), todayStr));
				return false;
			}
		}
		Main.println("Cannot find data-verified-date in article");
		return false;
	}

	@SuppressWarnings("unused")
	private static String QUIZ_DATA(String[] html) {
		Pattern quizdataPattern = Pattern.compile("^\\s*const QUIZ_DATA = \\{");
		Pattern pattern = Pattern.compile("answer: \\\"(.*?)\\\",");
		for(int i = 0; i < html.length; i++) {
			Matcher tm = quizdataPattern.matcher(html[i]);
			if(tm.find()) {
				for(int j = i; j < html.length; j++) {
					Matcher matcher = pattern.matcher(html[j]);
					if(matcher.find()) {
						Main.debug("Found line : " + tm.group(0));
						return matcher.group(1);
					}
				}
			}
		}
		Main.println("Cannot find " + quizdataPattern);
		return null;
	}
	
	@SuppressWarnings("unused")
	private static String quiz_answer_text(String[] html) {
		Pattern pattern = Pattern.compile("<div\\s+class=\"quiz-answer-text-area\"\\s*>\\s*<h3\\s+id=\"dynamic-answer\"\\s+class=\"quiz-answer-text text-size23\"\\s+data-ke-size=\"size23\">(.*?)</h3>\\s*</div>", Pattern.DOTALL);
		for(int i = 0; i < html.length; i++) {
			Matcher matcher = pattern.matcher(html[i]);
			if(matcher.find()) {
				Main.debug("Found line : " + matcher.group(0));
				return matcher.group(1);
			}
		}
		Main.println("Cannot find " + pattern.pattern());
	
		Pattern narrowPattern = Pattern.compile("\"quiz-answer-text\">(.*?)<");
		Main.debug("Check narrow pattern : " + narrowPattern.pattern());
		return Arrays.stream(html)
				.parallel()
				.map(narrowPattern::matcher)
				.filter(Matcher::find)
				.map(m -> m.group(0))
				.peek(Main::debug)
				.findAny().orElse(null);
	}
	
	/** @return true if the row's verified_date is today, format yyyy.MM.dd */
	private static boolean isVerifiedToday(List<String> columns) {
		final int CSV_VERIFIED_DATE_COL = 7;
		String verified = columns.size() > CSV_VERIFIED_DATE_COL ? columns.get(CSV_VERIFIED_DATE_COL).trim() : "";
		String todayStr = Main.getDate("yyyy.MM.dd");
		if (todayStr.equals(verified)) return true;
		Main.println("Skip \"%s\" - verified_date is \"%s\", not today(%s)".formatted(columns.get(0), verified, todayStr));
		return false;
	}
	public static void check_quiz_CSV(List<String> searchKeys, String[] out, int offset) {
		AtomicReference<String> ref = new AtomicReference<>();
		Stream.of("하나원큐 축구Play 퀴즈HANA", "KB 스타뱅킹 스타퀴즈", "SOL 출석 퀴즈", "신한 슈퍼 SOL 야구/상식 쏠퀴즈",
						"KB Pay 오늘의 퀴즈", "기후행동 기회소득").map(title -> getQuiz(title, arr -> {
					for (String line : arr) {
						Matcher m = CSV_URL_PATTERN.matcher(line);
						if (m.find()) {
							ref.set(m.group(1));
							Main.debug("Found csv file link : " + ref.get());
							return "Visited and found quiz CSV file";
						}
					}
					Main.println(CSV_URL_PATTERN.pattern() + " not found!");
					return null;
				})).filter(Objects::nonNull).findFirst();
		quiz_fetch_csv_ALL(ref.get(), searchKeys, out, offset);
	}
	private static boolean quiz_fetch_csv_ALL(String csvUrl, List<String> searchKeys, String[] out, int offset) {
		if(csvUrl == null ) {
			Main.println("csvUrl is null!");
			return false;
		}
		// searchKey - index mapping
		Map<String, Integer> keyIndexMap = new HashMap<>();
		for (int i = 0; i < searchKeys.size(); i++) {
			keyIndexMap.put(searchKeys.get(i), i);
		}

		String[] lines = HTML.getText(csvUrl);
		if(lines == null) return false;
		List<List<String>> parsedRows = parseCSV(String.join("\n", lines));

		for (int i = 1; i < parsedRows.size(); i++) { // header skip
			List<String> row = parsedRows.get(i);
			if (row.size() <= 2) continue;

			String question = row.get(0);
			Integer index = keyIndexMap.get(question.trim());
			if (index == null) continue;
			if (!isVerifiedToday(row)) continue;

			String answer = Main.fixString(row.get(2));
			Main.println("Found %s : \"%s\"".formatted(question, answer));
			out[index + offset] = (answer == null || answer.isEmpty()) ? null : answer;
		}
		return true;
	}
	
	private static List<List<String>> parseCSV(String csvText) {
	    List<List<String>> rows = new ArrayList<>();
	    List<String> currentRow = new ArrayList<>();
	    StringBuilder currentVal = new StringBuilder();

	    boolean insideQuote = false;

	    for (int i = 0; i < csvText.length(); i++) {
	        char c = csvText.charAt(i);
	        char next = (i + 1 < csvText.length()) ? csvText.charAt(i + 1) : '\0';

	        if (c == '"') {
	            if (insideQuote && next == '"') {
	                currentVal.append('"');
	                i++;
	            } else {
	                insideQuote = !insideQuote;
	            }
	        }
	        else if (c == ',' && !insideQuote) {
	            currentRow.add(currentVal.toString());
	            currentVal.setLength(0);
	        }
	        else if ((c == '\n' || c == '\r') && !insideQuote) {
	            if (c == '\r' && next == '\n') i++;
	            currentRow.add(currentVal.toString());
	            rows.add(currentRow);

	            currentRow = new ArrayList<>();
	            currentVal.setLength(0);
	        }
	        else {
	            currentVal.append(c);
	        }
	    }

	    if (currentVal.length() > 0 || !currentRow.isEmpty()) {
	        currentRow.add(currentVal.toString());
	        rows.add(currentRow);
	    }

	    return rows;
	}
}
