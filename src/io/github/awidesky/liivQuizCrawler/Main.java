package io.github.awidesky.liivQuizCrawler;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import io.github.awidesky.liivQuizCrawler.siteCrawlers.Tipistip;
import io.github.awidesky.liivQuizCrawler.siteCrawlers.Tstory;

public class Main {

	private static boolean debug = false;
	private static String[] oneLiner = new String[6];
	private static Consumer<String> out = s -> System.out.print(s);
	
	public static final String VERSION = "v2.6.7";
	
	public static void main(String[] args) {
		boolean skipCSV = false;
		
		Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
			println();
			println("Uncaught Exception thrown!!");
			printException(e);
		});

		for(int i = 0; i < args.length; i++) {
			switch (args[i]) {
			case "--getText":
				String link;
				if (i + 1 < args.length)
					link = args[i + 1];
				else {
					print("Enter link to print > ");
					Scanner sc = new Scanner(System.in);
					link = sc.nextLine();
					sc.close();
				}
				String[] text = HTML.getText(link);
				if(text == null) {
					println("Failed to fetch : " + link);
				} else {
					for (String s : text)
						println(s);
				}
				return;
				
			case "--debug":
				debug = true;
				break;
				
			case "--gui":
				Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
				JFrame f = new JFrame("LiivQuizCrawler " + VERSION);
				f.setSize(1000, 600);
				f.setLocation(dim.width/2-f.getSize().width/2, dim.height/2-f.getSize().height/2);
				f.setLayout(new BorderLayout());
				JTextArea ja = new JTextArea();
				ja.setEditable(false);
				ja.setLineWrap(true);
				out = s -> SwingUtilities.invokeLater(() -> { ja.append(s); ja.setCaretPosition(ja.getDocument().getLength()); });
				JScrollPane sp = new JScrollPane(ja, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
				f.add(sp, BorderLayout.CENTER);
				f.setVisible(true);
				f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
				break;

			case "--skipCSV":
				skipCSV = true;
				break;

			case "--help":
			case "-h":
				println("LiivQuizCrawler " + VERSION);
				println();
				println("Usage:");
				println(" java -jar LiivQuizCrawler.jar [options]");
				println();
				println("Options:");
				println(" --help, -h");
				println(" Show this help message.");
				println();
				println(" --getText <url>");
				println(" Extract and print text from the specified URL.");
				println(" If <url> is omitted, it will be requested interactively.");
				println();
				println(" --debug");
				println(" Enable debug vebose output.");
				println();
				println(" --gui");
				println(" Start with GUI console window.");
				println();
				println(" --skipCSV");
				println(" Skip Tstory quiz CSV check");
				return;

			default:
				println("Unknown option : " + args[i]);
				break;
			}

		}
		
		
		final String today = getDate("M월 d일");
		println("LiivQuizCrawler " + VERSION);
		debug("Today : " + today);


		println();
		if(!skipCSV) {
			println("Search CSV file that contains all quiz answers...");
			try {
				Tstory.check_quiz_CSV(List.of("신한 슈퍼 SOL 출석 퀴즈", "신한 슈퍼SOL 야구/상식 쏠퀴즈", "KB Pay 오늘의 퀴즈", "하나원큐 축구Play 퀴즈HANA",
						"KB 스타뱅킹 스타퀴즈", "기후행동 기회소득 오늘의 퀴즈"), oneLiner, 0);
			} catch (RuntimeException e) {
				printException(e);
			}
			println();
		}
		
		String[] arr;
		if(oneLiner[0] == null || oneLiner[1] == null) {
			arr = find_quiz("쏠퀴즈 정답 " + today, 7);
			if(arr != null) {
				for (int i = 1; i < arr.length - 1; i++) {
					if(arr[i].contains("퀴즈팡팡")) {
						continue;
					}
					if (arr[i].contains("출석퀴즈")) {
						if(!arr[i + 1].isEmpty()) {
							printf("%s : %s\n", arr[i], arr[i + 1]);
							oneLiner[0] = arr[i + 1];
						}
					} else if (arr[i].contains("쏠퀴즈")) {
						if(!arr[i + 1].isEmpty()) {
							printf("%s : %s\n", arr[i], arr[i + 1]);
							oneLiner[1] = arr[i + 1];
						}
					}
				}
			}
		}

		if(oneLiner[0] == null) {
			println();
			oneLiner[0] = getFirstFromSuppliers(Tipistip::getSOLQuizAnswer, Tstory::getSOLQuizAnswer);
		}
		if(oneLiner[1] == null) {
			println();
			oneLiner[1] = getFirstFromSuppliers(Tipistip::getSOLBaseballQuizAnswer, Tstory::getSOLBaseballQuizAnswer);
		}
		
		if(oneLiner[2] == null) {
			int hour = Integer.parseInt(getDate("HH"));
			if(hour < 10) {
				println("Skip KBPay - Current time : " + hour + ", not 10AM yet!");
			} else {
				println();
				oneLiner[2] = getFirstFromSuppliers(Tipistip::getKBPayQuizAnswer, Tstory::getKBPayQuizAnswer);
				if (oneLiner[2] == null) {
					arr = find_quiz("KB Pay 리브메이트 오늘의 퀴즈 정답 " + today, 1, Pattern.compile("정답은 '(.+?)'이다"));
					if (arr != null) {
						println("KB Pay 리브메이트 오늘의 퀴즈 : " + arr[0]);
						oneLiner[2] = arr[0];
					}
				}
			}
		}

		if(oneLiner[3] == null) {
			println();
			oneLiner[3] = getFirstFromSuppliers(Tipistip::getHanaQuizAnswer, Tstory::getHanaQuizAnswer);
		}

		if(oneLiner[4] == null) {
			println();
			oneLiner[4] = getFirstFromSuppliers(Tipistip::getKBQuizAnswer, Tstory::getKBQuizAnswer);
		}

		if(oneLiner[5] == null) {
			println();
			oneLiner[5] = getFirstFromSuppliers(Tipistip::getClimateQuizAnswer, Tstory::getClimateQuizAnswer);
		}

		println("\n");
		printf("신한 \"%s\"  \"%s\"  리브 \"%s\"  하나 \"%s\"  KB \"%s\"  기후 \"%s\"", (Object[])oneLiner);
		println();
	}
	
	@SafeVarargs
	private static String getFirstFromSuppliers(Supplier<String>... supp) {
		for (Supplier<String> s : supp) {
			try {
				String r = s.get();
				if (r != null) return r;
			} catch (RuntimeException e) {
				printException(e);
			}
		}
		return null;
	}

	public static void printException(Throwable e) {
		StringWriter sw = new StringWriter();
		e.printStackTrace(new PrintWriter(sw));
		println(sw.toString());
	}
	
	private static final String newsList = "https://www.bntnews.co.kr/article/list/bnt005005000"; 
	private static String[] find_quiz(String title, int n) {
		return find_quiz(title, n, Pattern.compile("<strong>(.+?)</strong>|<b>(.+?)</b>"));
	}
	private static String[] find_quiz(String title, int n, Pattern pattern) {
		try {
			String[] html = HTML.getText(newsList);
			if(html == null) return null;
			debug("HTML for news list loaded, lines : " + html.length + ", approx bytes : " + Arrays.stream(html).parallel().mapToInt(s -> s.length() * 2).sum());
			
			int ii = search(html, s -> s.contains(title));
			if(ii == -1) {
				println("Cannot find \"" + title + "\"" + " from " + newsList);
				return null;
			}
			printSurroundings(html, ii);
			Pattern linkPattern = Pattern.compile("(/article/view/bnt\\d+)");
			Matcher matcher = linkPattern.matcher(html[ii - 1]);
			while (!matcher.find()) {
				matcher = linkPattern.matcher(html[(--ii) - 1]);
			}
			String sol = "https://www.bntnews.co.kr" + matcher.group(1);
			debug("Found quiz link : " + sol);

			html = HTML.getText(sol);
			if(html == null) return null;
			debug("HTML for quiz loaded, lines : " + html.length + ", approx bytes : " + Arrays.stream(html).parallel().mapToInt(s -> s.length() * 2).sum());
			/* find title */
			Pattern titlePattern = Pattern.compile("<title>(.*?)</title>");
			int t = search(html, s -> titlePattern.matcher(s).find());
			if(t == -1) {
				println("Cannot find <title> from " + sol);
				return null;
			}
			matcher = titlePattern.matcher(html[t]);
			matcher.find();
			println(matcher.group(1).replace("| bnt뉴스", "").strip() + " : " + sol);
			
			/* find quiz answer */
			String[] ret = new String[n]; Arrays.fill(ret, "");
			int i = 0;
			for(int j = 0; j < html.length && i < n; j++) {
				matcher = pattern.matcher(html[j]);
				while (i < n && matcher.find()) {
					ret[i] = (matcher.group(1) != null ? matcher.group(1) : matcher.group(2)).strip();
					debug("ret[" + i + "] : " + ret[i]);
					i++;
				}
			}
			if(i < n) println("Cannot find pattern more than " + i + "(" + n + " expected): \"" + pattern.pattern() + "\" from " + title);
			return ret;
		} catch (Exception e) {
			printException(e);
			return null;
		}
	}
	
	private static int search(String[] arr, Predicate<String> pred) {
		return IntStream.range(0, arr.length)
				   .filter(i -> pred.test(arr[i]))
				   .findFirst().orElse(-1);
	}

	private static void printSurroundings(String[] arr, int idx) {
		if(!debug) return;
		
		int i = Math.max(idx - 5, 0);
		int j = Math.min(idx + 5, arr.length);
		println("Found \"" + arr[idx].strip() + "\" from line " + (idx + 1));
		for(int n = i; n < j; n++) println(arr[n]);
	}
	
	private static final Map<String, String> escapes = Map.of("&nbsp;", " ", "&quot;", "\"", "&amp;", "&", "&lt;", "<", "&gt;", ">");
	public static final Map<String, String>  numbers = Map.of("①", "1.", "②", "2.", "③", "3.", "④", "4.", "⑤", "5.");
	public static String fixString(String str) {
		if(str == null) return null;
		
		String ret = str.strip();
		for(Entry<String, String> e : escapes.entrySet()) {
			ret = ret.replace(e.getKey(), e.getValue());
		}
		for(Entry<String, String> e : numbers.entrySet()) {
			ret = ret.replace(e.getKey(), e.getValue());
		}
		return ret.isEmpty() ? null : ret.strip();
	}
	
	public static void debug(String str) {
		if(debug) println(str);
	}
	public static void println() {
		print("\n");
	}
	public static void println(String str) {
		print(str + "\n");
	}
	public static void printf(String str, Object... args) {
		print(str.formatted(args));
	}
	public static void print(String str) {
		out.accept(str);
	}
	
	public static boolean isDebug() {
		return debug;
	}
	
	public static String getDate(String format) {
		return DateTimeFormatter.ofPattern(format, Locale.ENGLISH)
					.format(LocalDateTime.now(ZoneId.of("Asia/Seoul")));
	}
}
