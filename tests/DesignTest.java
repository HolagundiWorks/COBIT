package local.dashboard;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Holds the app to its design standard, Material 3 in Carbon's colours: readable in its one light theme, one scale of type, corners and spacing, and no colour or size written down outside it. */
public final class DesignTest {
    private static final List<String> wrong=new ArrayList<>();
    private static int checks;

    public static void main(String[] none) throws Exception {
        Tokens theme=Tokens.LIGHT;
        for(int behind:new int[]{theme.background,theme.layer,theme.field}) {
            reads("text",theme.text,behind,4.5); reads("secondary text",theme.textSecondary,behind,4.5);
        }
        for(int behind:new int[]{theme.background,theme.layer}) {
            reads("link",theme.link,behind,4.5); reads("accent",theme.accent,behind,4.5); reads("error",theme.error,behind,4.3); reads("success",theme.successText,behind,4.5);
            reads("warning",theme.warningText,behind,4.5); reads("caution",theme.cautionText,behind,4.5); reads("focus",theme.focus,behind,3);
        }
        reads("field edge",theme.borderStrong,theme.background,3); reads("selected",theme.text,theme.highlight,4.5); reads("text on raised",theme.text,theme.raised,4.5);
        reads("notice",theme.text,theme.noticeFill,4.5); reads("primary button",theme.textOnColor,theme.action,4.5); reads("accent fill",theme.text,theme.accentFill,4.5);
        colours(theme,"res/values/colors.xml");
        List<Path> roots=new ArrayList<>(); for(String root:new String[]{"src","apps"}) if(Files.isDirectory(Paths.get(root))) roots.add(Paths.get(root));
        for(Path root:roots) for(Path file:files(root,".java")) if(!file.endsWith("Tokens.java")) {
            find(file,"0x[0-9a-fA-F]{8}\\b(?!L)","a colour that is not a token",".*(?:& ?0x|0x[0-9a-f]+ ?&|>>>|hash|serial).*");
            find(file,"[\"']#[0-9a-fA-F]{6}\\b","a colour that is not a token",null);
            find(file,"setTextSize\\((?:android\\.util\\.TypedValue\\.COMPLEX_UNIT_SP,)?[0-9]+f?\\)","a type size that is not in the scale",null);
            find(file,"setCornerRadius\\(dp\\([1-9]","a corner that is not in the shape scale",null);
        }
        // The same numbers in every one of the apps.
        Path from=Paths.get("src/local/dashboard"); String type=read(from.resolve("Type.java")).replace(" ",""),shape=read(from.resolve("Md.java")).replace(" ","");
        for(String need:new String[]{"CAPTION=11","BODY=13","HEADER=13","TITLE=14","HEADLINE=18","DISPLAY=24"}) { checks++; if(!type.contains(need)) wrong.add("Type.java: "+need+" is missing"); }
        for(String need:new String[]{"CORNER=8;","ICON=16,BUTTON=28,INPUT=32,TOUCH=36,","NotoSans.ttf"}) { checks++; if(!shape.contains(need)) wrong.add("Md.java: "+need+" is missing"); }
        // Light only.
        checks++; if(Files.exists(Paths.get("res/values-night"))) wrong.add("res/values-night is a dark theme");
        for(Path root:roots) for(Path file:files(root,".java")) find(file,"MODE_NIGHT_(?:YES|FOLLOW_SYSTEM|AUTO)|DayNight|UI_MODE_NIGHT","a theme other than light",null);
        // One font, on the screens, in the PDFs and on the PC page.
        for(Path root:roots) for(Path file:files(root,".java")) find(file,"IBMPlex|Typeface\\.(?:SANS_SERIF|SERIF|MONOSPACE|DEFAULT)|createFromAsset","a font other than Noto Sans",null);
        for(String page:new String[]{"assets/web.html","assets/web/index.html"}) if(Files.exists(Paths.get(page))) page(Paths.get(page));
        if(!wrong.isEmpty()) { wrong.forEach(System.err::println); System.err.println(wrong.size()+" of "+checks+" design checks failed"); System.exit(1); }
        System.out.println(checks+" design checks passed, tokens "+Tokens.VERSION);
    }

    private static void reads(String what,int colour,int behind,double least) {
        checks++; double contrast=Tokens.contrast(colour,behind);
        if(contrast<least) wrong.add(String.format("%s: contrast %.2f on %06x is under %.1f",what,contrast,behind&0xffffff,least));
    }

    /** The colours Android itself draws with are the same as the app's. */
    private static void colours(Tokens theme,String file) throws Exception {
        String text=read(Paths.get(file)); String[] names={"background","layer","field","raised","text","text_secondary","border","border_strong","link","highlight","error"};
        int[] tokens={theme.background,theme.layer,theme.field,theme.raised,theme.text,theme.textSecondary,theme.border,theme.borderStrong,theme.link,theme.highlight,theme.error};
        for(int i=0;i<names.length;i++) { checks++; String expected=String.format("<color name=\"%s\">#%06X</color>",names[i],tokens[i]&0xffffff); if(!text.contains(expected)) wrong.add(file+": expected "+expected); }
    }

    /** The PC's page: no colour outside its theme, and it answers to the settings for motion and contrast. */
    private static void page(Path file) throws Exception {
        String[] lines=read(file).split("\n"); boolean theme=false;
        for(int i=0;i<lines.length;i++) {
            if(lines[i].startsWith(":root")) theme=true;
            if(!theme && !lines[i].contains("<svg")) { checks++; Matcher found=Pattern.compile("#(?:[0-9a-f]{8}|[0-9a-f]{6}|[0-9a-f]{3,4})\\b").matcher(lines[i]);
                while(found.find()) if(!Arrays.asList("#fff","#0003","#0000004d").contains(found.group()) && !lines[i].contains("66;border-left")) wrong.add(file+":"+(i+1)+" "+found.group()+" is a colour that is not a token"); }
            if(theme && lines[i].endsWith("}")) theme=false;
        }
        for(String need:new String[]{"font-family:\"Noto Sans\"","color-scheme:light","prefers-reduced-motion","forced-colors","focus-visible","--radius:0","class=\"skip\"","font:400 13px/18px","align-items:center;height:40px;","gap:12px;height:28px;","input,select{width:100%;height:28px;","td{height:28px;"}) { checks++; if(!read(file).contains(need)) wrong.add(file+": "+need+" is missing"); }
    }

    private static void find(Path file,String pattern,String why,String allowed) throws Exception {
        String[] lines=read(file).split("\n"); Pattern look=Pattern.compile(pattern); checks++;
        for(int i=0;i<lines.length;i++) { Matcher found=look.matcher(lines[i]); if(found.find() && (allowed==null || !lines[i].matches(allowed))) wrong.add(file+":"+(i+1)+" "+found.group()+" is "+why); }
    }
    private static List<Path> files(Path root,String end) throws Exception { try(Stream<Path> all=Files.walk(root)) { return all.filter(one->one.toString().endsWith(end)).collect(Collectors.toList()); } }
    private static String read(Path file) throws Exception { return new String(Files.readAllBytes(file),StandardCharsets.UTF_8); }
}
