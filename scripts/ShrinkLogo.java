import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.imageio.ImageIO;

/** Build-time only. Exact upstream asset guard; no external image dependency. */
class ShrinkLogo {
    public static void main(String[] args) throws Exception {
        if(args.length!=1)throw new IllegalArgumentException("expected logo path");
        Path path=Path.of(args[0]);
        String sha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        if(!sha.equals("12dd7d954252fa5af3e38d40c76319fe07244abaeb1446a6afd6970d85eb502e"))
            throw new IllegalStateException("Upstream logo changed; review before modifying");
        BufferedImage original=ImageIO.read(path.toFile());
        if(original==null||original.getWidth()!=1024||original.getHeight()!=1024)
            throw new IllegalStateException("Unexpected logo dimensions");
        BufferedImage small=new BufferedImage(64,64,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=small.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(original,0,0,64,64,null);
        }finally{g.dispose();}
        if(!ImageIO.write(small,"PNG",path.toFile()))throw new IllegalStateException("PNG writer unavailable");
        if(Files.size(path)>32768)throw new IllegalStateException("Logo size cap exceeded");
        System.out.println("Logo reduced to "+Files.size(path)+" bytes (64x64)");
    }
}
