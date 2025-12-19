import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.List;
import javax.swing.Timer;
import javax.sound.sampled.*;


public class MazeRunner2D extends JPanel implements KeyListener {
    
    private static final int SIZE = 21;
    private static final int CELL_SIZE = 32;
    private static final int WIDTH = SIZE * CELL_SIZE;
    private static final int HEIGHT = SIZE * CELL_SIZE;
    private static final int TOTAL_COINS = 10;
    
    private enum GameState { MENU, CHARACTER_SELECT, PLAYING, WIN }
    private GameState state = GameState.MENU;
    
    private int[][] maze;
    private int playerX = 1, playerY = 1;
    private int startX = 1, startY = 1;
    private int finishX = SIZE - 2, finishY = SIZE - 2;
    private long startTime;
    private long finalTime = 0;
    
    // MONSTER SYSTEM (dari kode kedua)
    private int monster1X = -1, monster1Y = -1;
    private int monster2X = -1, monster2Y = -1;
    private boolean monster1Active = false;
    private boolean monster2Active = false;
    private int stepsSinceStart = 0;
    private static final int SPAWN_MONSTER1 = 8;
    private static final int SPAWN_MONSTER2 = 16;
    
    private Timer monsterTimer;
    private Timer confettiTimer;
    private Timer winAnimationTimer;
    private Timer menuAnimationTimer;
    private final Random random = new Random();
    
    // COINS SYSTEM 
    private Set<Point> coins = new HashSet<>();
    private int collectedCoins = 0;
    private Image coinImage, coinGateImage;
    
    // IMAGES 
    private Image wallImage, floorImage, finishImage, startImage;
    private Image monsterImage1, monsterImage2;
    
    // CHARACTER SYSTEM 
    private Image[] characterImages = new Image[6];
    private Image playerImage;
    private int selectedCharacter = 0;
    private String[] characterNames = {
        "ANYA", "MOE", "SCELA", 
        "ZIO", "ALEX", "TARA"
    };
    private Color[] characterColors = {
        new Color(255, 100, 100),
        new Color(100, 255, 100),
        new Color(100, 100, 255),
        new Color(150, 100, 255),
        new Color(255, 200, 100),
        new Color(100, 255, 255)
    };
    
    // MENU SYSTEM 
    private Image menuBackgroundImage;
    private Image menuTitleImage;
    private int mouseX = -1, mouseY = -1;
    private long menuAnimTime = 0;
    
    // ============== UI HOVER STATES ==============
    private boolean[] buttonHovered = {false, false, false}; // Menu utama: CHOOSE CHARACTER, HOW TO PLAY, EXIT
    private boolean[] charHovered = new boolean[6]; // Character select: 6 karakter
    private boolean playButtonHovered = false; // Tombol PLAY di character select
    private boolean backButtonHovered = false; // Tombol BACK di character select
    private boolean[] winButtonHovered = {false, false, false}; // Win screen: Home, Play Again, Close

    // ANIMATION SYSTEM 
    private class Sprinkle {
        float x, y, size, speedX, speedY, alpha;
        Color color;
        
        Sprinkle() {
            reset();
        }
        
        void reset() {
            x = random.nextFloat() * WIDTH;
            y = random.nextFloat() * HEIGHT;
            size = 1 + random.nextFloat() * 3;
            color = new Color(
                random.nextInt(200) + 55,
                random.nextInt(200) + 55,
                random.nextInt(200) + 55,
                100 + random.nextInt(155)
            );
            speedX = (random.nextFloat() - 0.5f) * 0.2f;
            speedY = (random.nextFloat() - 0.5f) * 0.2f;
            alpha = 100 + random.nextInt(155);
        }
        
        void update() {
            x += speedX;
            y += speedY;
            if (x < 0 || x > WIDTH) speedX *= -1;
            if (y < 0 || y > HEIGHT) speedY *= -1;
            x = Math.max(0, Math.min(WIDTH, x));
            y = Math.max(0, Math.min(HEIGHT, y));
            alpha = 100 + (float)(Math.sin(System.currentTimeMillis() * 0.001 + x * 0.01 + y * 0.01) * 50);
        }
        
        void draw(Graphics2D g) {
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int)alpha));
            g.fillOval((int)x, (int)y, (int)size, (int)size);
        }
    }
    
    private List<Sprinkle> sprinkles = new ArrayList<>();
    
    // WIN SCREEN ANIMATION (dari kode kedua)
    private List<Confetti> confettiList = new ArrayList<>();
    private float winScreenScale = 0f;
    private float winScreenAlpha = 0f;
    private float confettiAlpha = 0f;
    private boolean winAnimationActive = false;
    
    private class Confetti {
        float x, y, speed, size, rotation, rotationSpeed;
        Color color;
        
        Confetti() { reset(); }
        
        void reset() {
            x = random.nextFloat() * WIDTH;
            y = -random.nextFloat() * 100;
            speed = 2 + random.nextFloat() * 4;
            size = 4 + random.nextFloat() * 8;
            color = new Color(random.nextInt(256), random.nextInt(256), random.nextInt(256), 200);
            rotation = random.nextFloat() * 360;
            rotationSpeed = -2 + random.nextFloat() * 4;
        }
        
        void update() {
            y += speed;
            rotation += rotationSpeed;
            if (y > HEIGHT + 50) {
                reset();
                y = -random.nextFloat() * 50;
            }
        }
        
        void draw(Graphics2D g) {
            g.setColor(color);
            g.rotate(Math.toRadians(rotation), x, y);
            g.fillRect((int)(x - size/2), (int)(y - size/2), (int)size, (int)size);
            g.rotate(-Math.toRadians(rotation), x, y);
        }
    }
    
    // ALERT SYSTEM (dari kode kedua)
    private String alertText = "";
    private long alertTime = 0;

    // A* PATHFINDING (dari kode kedua)
    private static class Node implements Comparable<Node> {
        Point pos; Node parent; int g, h, f;
        Node(Point pos, Node parent, int g, int h) {
            this.pos = pos; this.parent = parent; this.g = g; this.h = h; this.f = g + h;
        }
        @Override public int compareTo(Node o) { return Integer.compare(this.f, o.f); }
        @Override public boolean equals(Object o) { return o instanceof Node && ((Node)o).pos.equals(pos); }
        @Override public int hashCode() { return pos.hashCode(); }
    }

    // ==================== SOUND SYSTEM ====================
    private Clip menuMusic;
    private Clip victorySound;
    private Clip defeatSound;
    private Clip monsterSpawnSound;
    
    // Music control
    private boolean musicEnabled = true;
    private boolean soundsEnabled = true;
    
    // CONSTRUCTOR
    public MazeRunner2D() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(new Color(20, 20, 40));
        setFocusable(true);
        addKeyListener(this);
        
        // Load images
        loadAllImages();
        
        // Initialize animations
        for (int i = 0; i < 150; i++) confettiList.add(new Confetti());
        for (int i = 0; i < 100; i++) sprinkles.add(new Sprinkle());
        
        // Initialize sounds
        initializeSounds();
        
        // Mouse listeners
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (state == GameState.MENU) handleMenuClick(e.getX(), e.getY());
                else if (state == GameState.CHARACTER_SELECT) handleCharacterSelectClick(e.getX(), e.getY());
                else if (state == GameState.WIN) handleWinScreenClick(e.getX(), e.getY());
            }
        });
        
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                mouseX = e.getX();
                mouseY = e.getY();
                if (state == GameState.MENU || state == GameState.CHARACTER_SELECT) {
                    updateHover();
                    repaint();
                } else if (state == GameState.WIN) {
                    updateWinScreenHover();
                    repaint();
                }
            }
        });
        
        // Timers
        monsterTimer = new Timer(500, e -> {
            if (state != GameState.PLAYING) return;
            if (monster1Active) moveMonsterWithAStar(1);
            if (monster2Active) moveMonsterWithAStar(2);
            checkCollision();
            repaint();
        });
        
        confettiTimer = new Timer(50, e -> {
            if (state == GameState.WIN) {
                for (Confetti c : confettiList) c.update();
                repaint();
            }
        });
        
        winAnimationTimer = new Timer(30, e -> {
            if (winAnimationActive) {
                winScreenScale = Math.min(1f, winScreenScale + 0.02f);
                winScreenAlpha = Math.min(1f, winScreenAlpha + 0.01f);
                confettiAlpha = Math.min(1f, confettiAlpha + 0.01f);
                if (winScreenScale >= 1f && winScreenAlpha >= 1f) winAnimationActive = false;
                repaint();
            }
        });
        
        menuAnimationTimer = new Timer(30, e -> {
            for (Sprinkle s : sprinkles) s.update();
            if (state == GameState.MENU) repaint();
        });
        
        menuAnimationTimer.start();
        generateMaze();
    }
    
    // ==================== SOUND INITIALIZATION ====================
    private void initializeSounds() {
        try {
            // Coba load 4 file suara game mazerunner
            menuMusic = loadSoundClip("sounds/menu.wav");
            victorySound = loadSoundClip("sounds/victory.wav");
            defeatSound = loadSoundClip("sounds/defeat.wav");
            monsterSpawnSound = loadSoundClip("sounds/munculmonster.wav");
            
            // Jika file tidak ditemukan, buat suara default
            if (menuMusic == null) menuMusic = createDefaultMenuSound();
            if (victorySound == null) victorySound = createDefaultVictorySound();
            if (defeatSound == null) defeatSound = createDefaultDefeatSound();
            if (monsterSpawnSound == null) monsterSpawnSound = createDefaultMonsterSound();
            
            // Start menu music
            if (musicEnabled && menuMusic != null) {
                menuMusic.loop(Clip.LOOP_CONTINUOUSLY);
            }
            
        } catch (Exception e) {
            System.err.println("Warning: Could not load sound files. Using beeps.");
            e.printStackTrace();
        }
    }
    
    private Clip loadSoundClip(String filename) {
        try {
            File soundFile = new File(filename);
            if (!soundFile.exists()) {
                // Coba load dari resources
                java.net.URL resource = getClass().getResource("/" + filename);
                if (resource != null) {
                    soundFile = new File(resource.toURI());
                } else {
                    // Coba cari di folder images juga
                    soundFile = new File("images/" + filename);
                }
            }
            
            if (soundFile.exists()) {
                AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(soundFile);
                Clip clip = AudioSystem.getClip();
                clip.open(audioInputStream);
                return clip;
            }
            System.err.println("Sound file not found: " + filename);
        } catch (Exception e) {
            System.err.println("Error loading sound file: " + filename);
        }
        return null;
    }
    
    // Buat suara default jika file tidak ada
    private Clip createDefaultMenuSound() {
        try {
            Clip clip = AudioSystem.getClip();
            // Buat nada menu sederhana
            byte[] buffer = new byte[44100]; // 1 detik
            for (int i = 0; i < buffer.length; i++) {
                double angle = i / 44100.0 * 440.0 * 2.0 * Math.PI; // A4
                buffer[i] = (byte)(Math.sin(angle) * 127);
            }
            AudioFormat format = new AudioFormat(44100, 8, 1, true, false);
            AudioInputStream ais = new AudioInputStream(
                new java.io.ByteArrayInputStream(buffer), format, buffer.length
            );
            clip.open(ais);
            return clip;
        } catch (Exception e) {
            return null;
        }
    }
    
    private Clip createDefaultVictorySound() {
        try {
            Clip clip = AudioSystem.getClip();
            // Nada kemenangan sederhana: do mi sol
            byte[] buffer = new byte[44100 * 2]; // 2 detik
            AudioFormat format = new AudioFormat(44100, 8, 1, true, false);
            
            for (int i = 0; i < buffer.length; i++) {
                double freq;
                if (i < 44100 / 2) freq = 523.25; // C5
                else if (i < 44100) freq = 659.25; // E5
                else if (i < 44100 * 1.5) freq = 783.99; // G5
                else freq = 1046.50; // C6
                
                double angle = i / 44100.0 * freq * 2.0 * Math.PI;
                buffer[i] = (byte)(Math.sin(angle) * 127);
            }
            
            AudioInputStream ais = new AudioInputStream(
                new java.io.ByteArrayInputStream(buffer), format, buffer.length
            );
            clip.open(ais);
            return clip;
        } catch (Exception e) {
            return null;
        }
    }
    
    private Clip createDefaultDefeatSound() {
        try {
            Clip clip = AudioSystem.getClip();
            // Nada kekalahan: rendah dan turun
            byte[] buffer = new byte[44100]; // 1 detik
            AudioFormat format = new AudioFormat(44100, 8, 1, true, false);
            
            for (int i = 0; i < buffer.length; i++) {
                double freq = 220.0 * (1.0 - i / (double)buffer.length); // Turun dari 220Hz ke 0Hz
                double angle = i / 44100.0 * freq * 2.0 * Math.PI;
                buffer[i] = (byte)(Math.sin(angle) * 127 * (1.0 - i / (double)buffer.length));
            }
            
            AudioInputStream ais = new AudioInputStream(
                new java.io.ByteArrayInputStream(buffer), format, buffer.length
            );
            clip.open(ais);
            return clip;
        } catch (Exception e) {
            return null;
        }
    }
    
    private Clip createDefaultMonsterSound() {
        try {
            Clip clip = AudioSystem.getClip();
            // Suara monster: growl rendah
            byte[] buffer = new byte[44100]; // 1 detik
            AudioFormat format = new AudioFormat(44100, 8, 1, true, false);
            
            for (int i = 0; i < buffer.length; i++) {
                // Kombinasi beberapa frekuensi rendah
                double angle1 = i / 44100.0 * 80.0 * 2.0 * Math.PI;
                double angle2 = i / 44100.0 * 120.0 * 2.0 * Math.PI;
                double angle3 = i / 44100.0 * 200.0 * 2.0 * Math.PI;
                buffer[i] = (byte)((Math.sin(angle1) * 0.5 + Math.sin(angle2) * 0.3 + Math.sin(angle3) * 0.2) * 127);
            }
            
            AudioInputStream ais = new AudioInputStream(
                new java.io.ByteArrayInputStream(buffer), format, buffer.length
            );
            clip.open(ais);
            return clip;
        } catch (Exception e) {
            return null;
        }
    }
    
    private void playSound(Clip clip) {
        if (clip != null && soundsEnabled) {
            if (clip.isRunning()) {
                clip.stop();
            }
            clip.setFramePosition(0);
            clip.start();
        }
    }
    
    private void stopMusic() {
        if (menuMusic != null && menuMusic.isRunning()) {
            menuMusic.stop();
        }
    }
    
    private void startMenuMusic() {
        if (musicEnabled && menuMusic != null) {
            menuMusic.setFramePosition(0);
            menuMusic.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }
    
    // ==================== END SOUND SYSTEM ====================
    
    private void loadAllImages() {
        // Load game images dari kode kedua
        wallImage = loadImage("dinding.png");
        floorImage = loadImage("batu.png");
        finishImage = loadImage("finish.png");
        startImage = loadImage("start.png");
        monsterImage1 = loadImage("monster1.png");
        monsterImage2 = loadImage("monster2.png");
        coinImage = loadImage("koin.png");
        coinGateImage = loadImage("gerbang.png");
        
        // Load menu images dari kode kedua
        menuBackgroundImage = loadImage("background.png");
        menuTitleImage = loadImage("title.png");
        
        // Load character images dari kode pertama
        characterImages[0] = loadImage("karakter1.png");
        characterImages[1] = loadImage("karakter2.png");
        characterImages[2] = loadImage("karakter3.png");
        characterImages[3] = loadImage("karakter4.png");
        characterImages[4] = loadImage("karakter5.png");
        characterImages[5] = loadImage("karakter6.png");
        playerImage = characterImages[0];
        
        // Create placeholders jika gambar tidak ada
        if (wallImage == null) wallImage = createPlaceholder(new Color(100,100,100), "WALL");
        if (floorImage == null) floorImage = createPlaceholder(new Color(34,139,34), "FLOOR");
        if (finishImage == null) finishImage = createPlaceholder(Color.YELLOW, "FINISH");
        if (startImage == null) startImage = createPlaceholder(Color.MAGENTA, "START");
        if (monsterImage1 == null) monsterImage1 = createPlaceholder(Color.RED, "MON1");
        if (monsterImage2 == null) monsterImage2 = createPlaceholder(new Color(180,0,255), "MON2");
        if (coinImage == null) coinImage = createCoinPlaceholder();
        if (coinGateImage == null) coinGateImage = createCoinGatePlaceholder();
        for (int i = 0; i < 6; i++) {
            if (characterImages[i] == null) {
                characterImages[i] = createCharacterPlaceholder(characterColors[i], characterNames[i].charAt(0));
            }
        }
    }
    
    private Image loadImage(String filename) {
        try {
            File file = new File("images/" + filename);
            if (file.exists()) return ImageIO.read(file);
            java.net.URL resource = getClass().getResource("/images/" + filename);
            if (resource != null) return ImageIO.read(resource);
            return null;
        } catch (IOException e) {
            return null;
        }
    }
    
    private Image createPlaceholder(Color color, String text) {
        BufferedImage img = new BufferedImage(CELL_SIZE, CELL_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, CELL_SIZE, CELL_SIZE);
        g.setColor(Color.BLACK);
        g.drawRect(0, 0, CELL_SIZE-1, CELL_SIZE-1);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 10));
        String display = text.length() > 6 ? text.substring(0,6) : text;
        FontMetrics fm = g.getFontMetrics();
        g.drawString(display, (CELL_SIZE-fm.stringWidth(display))/2, CELL_SIZE/2+3);
        g.dispose();
        return img;
    }
    
    private Image createCharacterPlaceholder(Color color, char initial) {
        BufferedImage img = new BufferedImage(CELL_SIZE, CELL_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(8, 8, 16, 16);
        g.fillRect(12, 4, 8, 4);
        g.setColor(Color.WHITE);
        g.fillRect(13, 6, 2, 2);
        g.fillRect(17, 6, 2, 2);
        g.setColor(Color.BLACK);
        g.setFont(new Font("Arial", Font.BOLD, 10));
        g.drawString(String.valueOf(initial), 14, 20);
        g.dispose();
        return img;
    }
    
    private Image createCoinPlaceholder() {
        BufferedImage img = new BufferedImage(CELL_SIZE, CELL_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(255,215,0));
        g.fillOval(4,4,CELL_SIZE-8,CELL_SIZE-8);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2));
        g.drawOval(4,4,CELL_SIZE-8,CELL_SIZE-8);
        g.setColor(new Color(255,255,200,180));
        g.fillOval(CELL_SIZE/3,CELL_SIZE/3,CELL_SIZE/4,CELL_SIZE/4);
        g.dispose();
        return img;
    }
    
    private Image createCoinGatePlaceholder() {
        BufferedImage img = new BufferedImage(CELL_SIZE, CELL_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(100,100,100,200));
        g.fillRect(0,0,CELL_SIZE,CELL_SIZE);
        g.setColor(Color.YELLOW);
        g.fillOval(8,8,CELL_SIZE-16,CELL_SIZE-16);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2));
        g.drawRect(CELL_SIZE/2-4,10,8,10);
        g.fillArc(CELL_SIZE/2-6,15,12,12,0,180);
        g.setColor(Color.ORANGE);
        g.setFont(new Font("Arial", Font.BOLD,12));
        g.drawString("GATE",8,CELL_SIZE-5);
        g.dispose();
        return img;
    }

    // MENU METHODS (dari kode pertama dengan animasi kode kedua)
    private void updateHover() {
        if (state == GameState.MENU) {
            int centerX = getWidth() / 2;
            int titleY = getHeight() * 15 / 100;
            int charPreviewY = titleY + 70;
            int startY = charPreviewY + 200;
            for (int i = 0; i < 3; i++) {
                int y = startY + i * 55;
                buttonHovered[i] = mouseX >= centerX - 110 && mouseX <= centerX + 110 && mouseY >= y - 20 && mouseY <= y + 20;
            }
        } else if (state == GameState.CHARACTER_SELECT) {
            int startX = (getWidth() - 400) / 2;
            int startY = 180;
            for (int i = 0; i < 6; i++) {
                int row = i / 3, col = i % 3;
                int x = startX + col * 140, y = startY + row * 140;
                charHovered[i] = mouseX >= x && mouseX <= x + 100 && mouseY >= y && mouseY <= y + 120;
            }
            int centerX = getWidth() / 2;
            int playY = getHeight() - 150;
            playButtonHovered = (mouseX >= centerX - 80 && mouseX <= centerX + 80 && 
                                mouseY >= playY - 25 && mouseY <= playY + 25);
            int backY = getHeight() - 90;
            backButtonHovered = (mouseX >= centerX - 80 && mouseX <= centerX + 80 && 
                                mouseY >= backY - 25 && mouseY <= backY + 25);
        }
    }
    
    private void updateWinScreenHover() {
        // Reset semua tombol win screen
        for (int i = 0; i < 3; i++) {
            winButtonHovered[i] = false;
        }
        
        // Hitung posisi panel
        int centerX = getWidth() / 2;
        int centerY = getHeight() / 2;
        int panelWidth = 600;
        int panelHeight = 400;
        int panelX = centerX - panelWidth / 2;
        int panelY = centerY - panelHeight / 2;
        
        // Parameter tombol
        int buttonY = panelY + panelHeight - 80;
        int buttonWidth = 50;
        int buttonHeight = 45;
        int buttonSpacing = 20;
        
        // Hitung total width dan start position
        int totalButtonsWidth = (buttonWidth * 3) + (buttonSpacing * 2);
        int startX = panelX + (panelWidth - totalButtonsWidth) / 2;
        
        // Update hover state untuk setiap tombol
        for (int i = 0; i < 3; i++) {
            int buttonX = startX + i * (buttonWidth + buttonSpacing);
            
            // Periksa apakah mouse di atas tombol
            winButtonHovered[i] = mouseX >= buttonX && mouseX <= buttonX + buttonWidth && mouseY >= buttonY && mouseY <= buttonY + buttonHeight;
        }
    }
    
    private void handleMenuClick(int x, int y) {
        int centerX = getWidth() / 2;
        int titleY = getHeight() * 15 / 100;
        int charPreviewY = titleY + 70;
        int startY = charPreviewY + 200;
        
        for (int i = 0; i < 3; i++) {
            int buttonY = startY + i * 55;
            if (x >= centerX - 110 && x <= centerX + 110 && y >= buttonY - 20 && y <= buttonY + 20) {
                if (i == 0) {
                    state = GameState.CHARACTER_SELECT;
                    repaint();
                } else if (i == 1) {
                    JOptionPane.showMessageDialog(this,
                        "Kumpulkan semua 10 koin sebelum mencapai finish!\n" +
                        "Waspadai monster yang muncul setelah langkah tertentu.\n\n" +
                        "Kontrol:\n" +
                        "W/A/S/D atau Arrow Keys: Gerak\n" +
                        "R: Restart game\n\n" +
                        "Tips:\n" +
                        "- Kumpulkan semua koin untuk membuka finish\n" +
                        "- Monster 1 muncul setelah 8 langkah\n" +
                        "- Monster 2 muncul setelah 16 langkah",
                        "Cara Bermain", JOptionPane.INFORMATION_MESSAGE);
                } else if (i == 2) System.exit(0);
                break;
            }
        }
    }
    
    private void handleCharacterSelectClick(int x, int y) {
        int startX = (getWidth() - 400) / 2;
        int startY = 180;
        for (int i = 0; i < 6; i++) {
            int row = i / 3, col = i % 3;
            int charX = startX + col * 140, charY = startY + row * 140;
            if (x >= charX && x <= charX + 100 && y >= charY && y <= charY + 120) {
                selectedCharacter = i;
                playerImage = characterImages[i];
                repaint();
                break;
            }
        }
        int centerX = getWidth() / 2;
        int playY = getHeight() - 150;
        if (x >= centerX - 80 && x <= centerX + 80 && y >= playY - 25 && y <= playY + 25) {
            startGame();
        }
        int backY = getHeight() - 90;
        if (x >= centerX - 80 && x <= centerX + 80 && y >= backY - 25 && y <= backY + 25) {
            state = GameState.MENU;
            repaint();
        }
    }
    
    private void handleWinScreenClick(int x, int y) {
        // Hitung posisi panel
        int centerX = getWidth() / 2;
        int centerY = getHeight() / 2;
        int panelWidth = 600;
        int panelHeight = 400;
        int panelX = centerX - panelWidth / 2;
        int panelY = centerY - panelHeight / 2;
        
        // Parameter tombol
        int buttonY = panelY + panelHeight - 80;
        int buttonWidth = 50;
        int buttonHeight = 45;
        int buttonSpacing = 20;
        
        // Hitung total width dan start position
        int totalButtonsWidth = (buttonWidth * 3) + (buttonSpacing * 2);
        int startX = panelX + (panelWidth - totalButtonsWidth) / 2;
        
        // Cek setiap tombol
        for (int i = 0; i < 3; i++) {
            int buttonX = startX + i * (buttonWidth + buttonSpacing);
            
            // Cek klik dengan posisi tombol yang sudah di-scaling
            if (x >= buttonX && x <= buttonX + buttonWidth &&
                y >= buttonY && y <= buttonY + buttonHeight) {
                
                if (i == 0) { // Home
                    goToMenu();
                } else if (i == 1) { // Play Again
                    startGame();
                } else if (i == 2) { // Close
                    System.exit(0);
                }
                break;
            }
        }
    }
    
    private void startGame() {
        state = GameState.PLAYING;
        playerX = startX; playerY = startY;
        generateMaze();
        spawnCoins();
        monster1X = monster1Y = monster2X = monster2Y = -1;
        monster1Active = monster2Active = false;
        collectedCoins = 0;
        stepsSinceStart = 0;
        alertText = "";
        finalTime = 0;
        winScreenScale = 0f; winScreenAlpha = 0f; confettiAlpha = 0f;
        winAnimationActive = false;
        monsterTimer.stop(); winAnimationTimer.stop(); confettiTimer.stop();
        
        // Sound: Stop menu music saat mulai game
        stopMusic();
        
        startTime = System.currentTimeMillis();
        repaint();
        requestFocusInWindow();
    }
    
    private void goToMenu() {
        state = GameState.MENU;
        monsterTimer.stop(); winAnimationTimer.stop(); confettiTimer.stop();
        menuAnimationTimer.start();
        
        // Sound: Start menu music saat kembali ke menu
        startMenuMusic();
        
        repaint();
    }
    
    // GAME LOGIC (dari kode kedua)
    private void generateMaze() {
        maze = new int[SIZE][SIZE];
        for (int i = 0; i < SIZE; i++) Arrays.fill(maze[i], 1);
        Stack<Point> stack = new Stack<>();
        maze[startY][startX] = 0;
        stack.push(new Point(startX, startY));
        int[] dx = {0,0,2,-2}, dy = {2,-2,0,0};
        while (!stack.isEmpty()) {
            Point p = stack.peek();
            int x = p.x, y = p.y;
            ArrayList<Integer> dirs = new ArrayList<>(Arrays.asList(0,1,2,3));
            Collections.shuffle(dirs);
            boolean found = false;
            for (int d : dirs) {
                int nx = x + dx[d], ny = y + dy[d];
                if (nx>0 && nx<SIZE-1 && ny>0 && ny<SIZE-1 && maze[ny][nx]==1) {
                    maze[y+dy[d]/2][x+dx[d]/2] = 0;
                    maze[ny][nx] = 0;
                    stack.push(new Point(nx, ny));
                    found = true;
                    break;
                }
            }
            if (!found) stack.pop();
        }
        maze[finishY][finishX] = 0;
        addRandomShortcuts();
    }
    
    private void addRandomShortcuts() {
        int shortcuts = 0;
        for (int i = 0; i < SIZE * 3; i++) {
            int x = random.nextInt(SIZE-2) + 1, y = random.nextInt(SIZE-2) + 1;
            if (maze[y][x] == 1) {
                int openNeighbors = 0;
                if (x>0 && maze[y][x-1]==0) openNeighbors++; if (x<SIZE-1 && maze[y][x+1]==0) openNeighbors++;
                if (y>0 && maze[y-1][x]==0) openNeighbors++; if (y<SIZE-1 && maze[y+1][x]==0) openNeighbors++;
                if (openNeighbors >= 2) { maze[y][x] = 0; shortcuts++; }
            }
        }
    }
    
    private void spawnCoins() {
        coins.clear();
        int placed = 0, attempts = 0, maxAttempts = TOTAL_COINS * 20;
        while (placed < TOTAL_COINS && attempts < maxAttempts) {
            int x = random.nextInt(SIZE-4) + 2, y = random.nextInt(SIZE-4) + 2;
            if (maze[y][x]==0 && (x!=startX||y!=startY) && (x!=finishX||y!=finishY) && !coins.contains(new Point(x,y))) {
                coins.add(new Point(x, y));
                placed++;
            }
            attempts++;
        }
    }
    
    private void checkCoinPickup() {
        Point playerPos = new Point(playerX, playerY);
        if (coins.remove(playerPos)) {
            collectedCoins++;
            Toolkit.getDefaultToolkit().beep();
            repaint();
        }
    }
    
    private boolean isFinishOpen() {
        return collectedCoins >= TOTAL_COINS;
    }
    
    private void trySpawnMonsters() {
        if (!monster1Active && stepsSinceStart >= SPAWN_MONSTER1) {
            spawnMonster(1, startX, startY);
            monster1Active = true;
            showAlert("MONSTER DARI BELAKANG MUNCUL!", Color.RED);
            
            // Sound: Play monster spawn sound
            if (monsterSpawnSound != null) {
                playSound(monsterSpawnSound);
            }
            
            monsterTimer.start();
        }
        if (!monster2Active && stepsSinceStart >= SPAWN_MONSTER2) {
            spawnMonster(2, finishX, finishY);
            monster2Active = true;
            showAlert("MONSTER DARI DEPAN DATANG!", new Color(200,0,255));
            
            // Sound: Play monster spawn sound
            if (monsterSpawnSound != null) {
                playSound(monsterSpawnSound);
            }
        }
    }
    
    private void spawnMonster(int which, int preferX, int preferY) {
        if (maze[preferY][preferX]==0 && (preferX!=playerX||preferY!=playerY)) {
            if (which==1) { monster1X=preferX; monster1Y=preferY; }
            else { monster2X=preferX; monster2Y=preferY; }
            return;
        }
        int[][] offsets = {{0,0},{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
        for (int[] offset : offsets) {
            int tx = preferX + offset[0], ty = preferY + offset[1];
            if (tx>0 && tx<SIZE-1 && ty>0 && ty<SIZE-1 && maze[ty][tx]==0 && (tx!=playerX||ty!=playerY)) {
                if (which==1) { monster1X=tx; monster1Y=ty; }
                else { monster2X=tx; monster2Y=ty; }
                return;
            }
        }
    }
    
    private void showAlert(String text, Color color) {
        alertText = text;
        alertTime = System.currentTimeMillis();
        Toolkit.getDefaultToolkit().beep();
        new Thread(() -> {
            try {
                JFrame f = (JFrame) SwingUtilities.getWindowAncestor(this);
                if (f != null) {
                    Point original = f.getLocation();
                    for (int i = 0; i < 6; i++) {
                        int offset = (i%2==0)?5:-5;
                        f.setLocation(original.x + offset, original.y);
                        Thread.sleep(50);
                    }
                    f.setLocation(original);
                }
            } catch (Exception ignored) {}
        }).start();
    }
    
    private int heuristic(Point a, Point b) {
        return Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
    }
    
    private List<Point> findPathAStar(Point start, Point goal) {
        PriorityQueue<Node> openSet = new PriorityQueue<>();
        Map<Point, Node> allNodes = new HashMap<>();
        Set<Point> closedSet = new HashSet<>();
        Node startNode = new Node(start, null, 0, heuristic(start, goal));
        openSet.offer(startNode);
        allNodes.put(start, startNode);
        int[] dx = {0,0,1,-1}, dy = {1,-1,0,0};
        while (!openSet.isEmpty()) {
            Node current = openSet.poll();
            if (current.pos.equals(goal)) {
                List<Point> path = new ArrayList<>();
                Node node = current;
                while (node != null) { path.add(node.pos); node = node.parent; }
                Collections.reverse(path);
                return path;
            }
            closedSet.add(current.pos);
            for (int i = 0; i < 4; i++) {
                int nx = current.pos.x + dx[i], ny = current.pos.y + dy[i];
                if (nx<=0 || nx>=SIZE-1 || ny<=0 || ny>=SIZE-1 || maze[ny][nx]==1) continue;
                Point neighborPos = new Point(nx, ny);
                if (closedSet.contains(neighborPos)) continue;
                int newG = current.g + 1;
                Node neighbor = allNodes.get(neighborPos);
                if (neighbor == null || newG < neighbor.g) {
                    int h = heuristic(neighborPos, goal);
                    Node newNode = new Node(neighborPos, current, newG, h);
                    allNodes.put(neighborPos, newNode);
                    openSet.offer(newNode);
                }
            }
        }
        return null;
    }
    
    private void moveMonsterWithAStar(int which) {
        int mx, my;
        if (which == 1) { if (monster1X<0) return; mx=monster1X; my=monster1Y; }
        else { if (monster2X<0) return; mx=monster2X; my=monster2Y; }
        if (Math.abs(mx-playerX)+Math.abs(my-playerY) <= 1) return;
        Point start = new Point(mx, my), goal = new Point(playerX, playerY);
        List<Point> path = findPathAStar(start, goal);
        if (path != null && path.size() > 1) {
            Point next = path.get(1);
            if (which==1) { monster1X=next.x; monster1Y=next.y; }
            else { monster2X=next.x; monster2Y=next.y; }
        }
    }
    
    private void checkCollision() {
        if ((monster1Active && playerX==monster1X && playerY==monster1Y) ||
            (monster2Active && playerX==monster2X && playerY==monster2Y)) {
            
            // Sound: Play defeat sound
            if (defeatSound != null) {
                playSound(defeatSound);
            }
            
            state = GameState.MENU;
            monsterTimer.stop();
            
            // Sound: Start menu music saat kembali ke menu
            startMenuMusic();
            
            JOptionPane.showMessageDialog(this, 
                "💀 GAME OVER!\n\n" +
                "Kamu tertangkap monster!\n\n" +
                "📊 Statistik Akhir:\n" +
                "• Koin: " + collectedCoins + "/" + TOTAL_COINS + "\n" +
                "• Langkah: " + stepsSinceStart + "\n" +
                "• Waktu: " + ((System.currentTimeMillis() - startTime) / 1000) + " detik\n\n" +
                "Coba lagi dan hindari monster!",
                "KALAH!", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void winGame() {
        // Sound: Play victory sound
        if (victorySound != null) {
            playSound(victorySound);
        }
        
        state = GameState.WIN;
        monsterTimer.stop();
        finalTime = (System.currentTimeMillis() - startTime) / 1000;
        winAnimationActive = true;
        winScreenScale = 0f; winScreenAlpha = 0f; confettiAlpha = 0f;
        winAnimationTimer.start();
        confettiTimer.start();
        Toolkit.getDefaultToolkit().beep();
    }
    
    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();
        if (key == KeyEvent.VK_ESCAPE) { 
            goToMenu(); 
            return; 
        }
        if (state == GameState.WIN) {
            if (key == KeyEvent.VK_R) startGame();
            else if (key == KeyEvent.VK_H) goToMenu();
            return;
        }
        if (state == GameState.CHARACTER_SELECT) {
            if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_6) {
                int charIndex = key - KeyEvent.VK_1;
                if (charIndex >= 0 && charIndex < 6) {
                    selectedCharacter = charIndex;
                    playerImage = characterImages[charIndex];
                    repaint();
                }
            } else if (key == KeyEvent.VK_ENTER) startGame();
            else if (key == KeyEvent.VK_ESCAPE) { 
                state = GameState.MENU; 
                repaint(); 
            }
            return;
        }
        if (state != GameState.PLAYING) return;
        int nx = playerX, ny = playerY;
        switch (key) {
            case KeyEvent.VK_W: case KeyEvent.VK_UP: ny--; break;
            case KeyEvent.VK_S: case KeyEvent.VK_DOWN: ny++; break;
            case KeyEvent.VK_A: case KeyEvent.VK_LEFT: nx--; break;
            case KeyEvent.VK_D: case KeyEvent.VK_RIGHT: nx++; break;
            case KeyEvent.VK_R: startGame(); return;
        }
        if (nx>0 && nx<SIZE-1 && ny>0 && ny<SIZE-1 && maze[ny][nx]==0) {
            playerX = nx; playerY = ny;
            stepsSinceStart++;
            trySpawnMonsters();
            checkCoinPickup();
        }
        if (playerX==finishX && playerY==finishY && isFinishOpen()) winGame();
        checkCollision();
        repaint();
    }
    
    @Override public void keyReleased(KeyEvent e) {}
    @Override public void keyTyped(KeyEvent e) {}
    
    // PAINTING METHODS
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        if (state == GameState.MENU) {
            drawMenu(g2d);
        } else if (state == GameState.CHARACTER_SELECT) {
            drawCharacterSelect(g2d);
        } else if (state == GameState.PLAYING) {
            drawGame(g2d);
        } else if (state == GameState.WIN) {
            drawGame(g2d);
            drawWinScreen(g2d);
        }
    }
    
    // MENU 
    private void drawMenu(Graphics2D g) {
        menuAnimTime = System.currentTimeMillis();
        
        // Draw sprinkle background 
        for (Sprinkle s : sprinkles) s.draw(g);
        
        // Background image atau gradient
        if (menuBackgroundImage != null) {
            g.drawImage(menuBackgroundImage, 0, 0, getWidth(), getHeight(), null);
        } else {
            GradientPaint gradient = new GradientPaint(0,0,new Color(10,10,40),getWidth(),getHeight(),new Color(40,10,80));
            g.setPaint(gradient);
            g.fillRect(0,0,getWidth(),getHeight());
        }
        
        // Overlay gelap
        g.setColor(new Color(0,0,0,130));
        g.fillRect(0,0,getWidth(),getHeight());
        
        // ANIMASI BINTANG
        g.setColor(Color.WHITE);
        for (int i = 0; i < 70; i++) {
            double speed = 0.0005 + i * 0.00002;
            double angle = menuAnimTime * speed + i * 0.3;
            int x = (int)(Math.sin(angle) * 180 + (i * 31) % getWidth()) % getWidth();
            int y = (int)(Math.cos(angle * 0.7) * 100 + (i * 23)) % getHeight();
            int size = 1 + (i % 4);
            int alpha = 100 + (int)(Math.sin(menuAnimTime * 0.002 + i) * 80);
            g.setColor(new Color(255,255,255,alpha));
            g.fillOval(x,y,size,size);
        }
        
        // JUDUL
        int titleFontSize = Math.min(100, getWidth() / 12);
        Font titleFont = new Font("Arial Black", Font.BOLD, titleFontSize);
        String title = "MAZE RUNNER 2D";
        FontMetrics fm = g.getFontMetrics(titleFont);
        int titleX = (getWidth() - fm.stringWidth(title)) / 2;
        int titleY = getHeight() * 15 / 100;
        float pulse = (float)(Math.sin(menuAnimTime * 0.003) * 0.3 + 0.7);
        g.setFont(titleFont);
        for (int i = 0; i < 8; i++) {
            float alpha = 30 * pulse;
            g.setColor(new Color(100,200,255,(int)alpha));
            g.drawString(title, titleX + i - 4, titleY + i - 4);
        }
        g.setColor(new Color(20,20,60,200));
        g.drawString(title, titleX + 3, titleY + 3);
        GradientPaint titleGradient = new GradientPaint(titleX,titleY,new Color(0,200,255),titleX,titleY+60,new Color(100,255,200));
        g.setPaint(titleGradient);
        g.drawString(title, titleX, titleY);
        g.setColor(new Color(255,255,255,100));
        g.drawString(title, titleX - 1, titleY - 1);
        
        // PREVIEW KARAKTER 
        int charPreviewSize = Math.min(CELL_SIZE * 3, getWidth() / 5);
        int charPreviewX = getWidth() / 2 - charPreviewSize / 2;
        int charPreviewY = titleY + 70;
        g.setColor(new Color(characterColors[selectedCharacter].getRed(),
                           characterColors[selectedCharacter].getGreen(),
                           characterColors[selectedCharacter].getBlue(), 60));
        for (int i = 1; i <= 10; i++) {
            g.fillOval(charPreviewX - i, charPreviewY - i, charPreviewSize + i*2, charPreviewSize + i*2);
        }
        g.drawImage(playerImage, charPreviewX, charPreviewY, charPreviewSize, charPreviewSize, this);
        int nameFontSize = Math.min(20, getWidth() / 40);
        g.setFont(new Font("Monospaced", Font.BOLD, nameFontSize));
        g.setColor(characterColors[selectedCharacter]);
        String charName = characterNames[selectedCharacter];
        fm = g.getFontMetrics();
        int nameY = charPreviewY + charPreviewSize + 30;
        g.drawString(charName, (getWidth() - fm.stringWidth(charName)) / 2, nameY);
    
        
        // Subtitle
        int subtitleFontSize = Math.min(18, getWidth() / 50);
        g.setFont(new Font("Monospaced", Font.BOLD, subtitleFontSize));
        g.setColor(new Color(180,255,180));
        String subtitle = "Ready to play as " + characterNames[selectedCharacter] + "?";
        fm = g.getFontMetrics();
        g.drawString(subtitle, (getWidth() - fm.stringWidth(subtitle)) / 2, nameY + 25);
        
        // TOMBOL MENU 
        int centerX = getWidth() / 2;
        int startY = nameY + 70;
        String[] buttons = {"👤 CHOOSE CHARACTER", "📖 HOW TO PLAY", "🚪 EXIT"};
        for (int i = 0; i < buttons.length; i++) {
            int y = startY + i * 55;
            boolean hover = buttonHovered[i];
            if (hover) {
                g.setColor(new Color(100,150,255,100));
                g.fillRoundRect(centerX - 120, y - 22, 240, 44, 22, 22);
            }
            GradientPaint btnGrad = hover ?
                new GradientPaint(0,y-18,new Color(120,180,255),0,y+18,new Color(60,100,255)) :
                new GradientPaint(0,y-18,new Color(80,120,220),0,y+18,new Color(40,60,150));
            g.setPaint(btnGrad);
            g.fillRoundRect(centerX - 110, y - 18, 220, 36, 18, 18);
            g.setColor(hover ? Color.CYAN : new Color(180,220,255));
            g.setStroke(new BasicStroke(hover ? 3 : 2));
            g.drawRoundRect(centerX - 110, y - 18, 220, 36, 18, 18);
            int buttonFontSize = hover ? Math.min(16, getWidth() / 50) : Math.min(14, getWidth() / 55);
            g.setFont(new Font("Monospaced", Font.BOLD, buttonFontSize));
            g.setColor(Color.WHITE);
            fm = g.getFontMetrics();
            int textX = centerX - fm.stringWidth(buttons[i]) / 2;
            g.drawString(buttons[i], textX, y + 6);
        }
        
        // INSTRUCTIONS
        String[] instructions = {
            "🎯 Kumpulkan semua " + TOTAL_COINS + " koin untuk membuka pintu finish!",
            "👾 Waspadai monster yang akan mengejarmu!",
            "⏱️ Kerjakan dengan cepat sebelum monster menangkapmu!"
        };

        // Atur font untuk instructions
        g.setFont(new Font("Monospaced", Font.PLAIN, 14));
        g.setColor(new Color(200, 230, 255, 200));

        int instY = getHeight() - 120; // Di atas footer
        for (int i = 0; i < instructions.length; i++) {
            FontMetrics instfm = getFontMetrics(g.getFont());
            int x = (getWidth() - instfm.stringWidth(instructions[i])) / 2;
            g.drawString(instructions[i], x, instY + i * 25);
        }
// Footer
        int footerFontSize = Math.min(30, getWidth() / 50);
        g.setFont(new Font("Monospaced", Font.ITALIC, footerFontSize));
        g.setColor(new Color(255,255,255,150));
        String footer = "© 2025 Maze Runner 2D - Click START to begin!";
        g.drawString(footer, (getWidth() - g.getFontMetrics().stringWidth(footer)) / 2, getHeight() - 20);
    }
    
    // CHARACTER SELECT (dari kode pertama)
    private void drawCharacterSelect(Graphics2D g) {
        menuAnimTime = System.currentTimeMillis();
        
        // Sprinkle background
        for (Sprinkle s : sprinkles) s.draw(g);
        
        if (menuBackgroundImage != null) {
            g.drawImage(menuBackgroundImage, 0, 0, getWidth(), getHeight(), null);
        } else {
            g.setColor(new Color(10,40,10));
            g.fillRect(0,0,getWidth(),getHeight());
        }
        g.setColor(new Color(0,0,0,180));
        g.fillRect(0,0,getWidth(),getHeight());
        
        // Judul
        int titleFontSize = Math.min(80, getWidth() / 16);
        Font titleFont = new Font("Arial Black", Font.BOLD, titleFontSize);
        g.setFont(titleFont);
        g.setColor(Color.WHITE);
        String title = "CHOOSE YOUR HERO";
        FontMetrics fm = g.getFontMetrics();
        int titleX = (getWidth() - fm.stringWidth(title)) / 2;
        int titleY = 80;
        g.setColor(new Color(100,200,255,100));
        for (int i = 0; i < 5; i++) {
            g.drawString(title, titleX + i, titleY + i);
        }
        g.setColor(new Color(200,230,255));
        g.drawString(title, titleX, titleY);
        
        int subtitleFontSize = Math.min(28, getWidth() / 45);
        Font subtitleFont = new Font("Monospaced", Font.BOLD, subtitleFontSize);
        g.setFont(subtitleFont);
        g.setColor(new Color(180,255,180));
        String subtitle = "Click on a character to select, then press PLAY";
        fm = g.getFontMetrics(subtitleFont);
        g.drawString(subtitle, (getWidth() - fm.stringWidth(subtitle)) / 2, titleY + 40);
        
        // Grid karakter (2 baris x 3 kolom)
        int startX = (getWidth() - 400) / 2;
        int startY = 180;
        for (int i = 0; i < 6; i++) {
            int row = i / 3, col = i % 3;
            int x = startX + col * 140, y = startY + row * 140;
            boolean hover = charHovered[i], selected = (i == selectedCharacter);
            if (selected) {
                g.setColor(new Color(characterColors[i].getRed(),characterColors[i].getGreen(),characterColors[i].getBlue(),80));
                g.fillRoundRect(x - 10, y - 10, 120, 140, 20, 20);
                g.setColor(new Color(characterColors[i].getRed(),characterColors[i].getGreen(),characterColors[i].getBlue(),40));
                for (int j = 1; j <= 5; j++) {
                    g.drawRoundRect(x - 10 - j, y - 10 - j, 120 + j*2, 140 + j*2, 20, 20);
                }
            } else if (hover) {
                g.setColor(new Color(255,255,255,30));
                g.fillRoundRect(x, y, 100, 120, 15, 15);
            }
            if (selected) {
                g.setColor(characterColors[i]);
                g.setStroke(new BasicStroke(4));
                g.drawRoundRect(x, y, 100, 120, 15, 15);
                g.setColor(new Color(255,255,255,100));
                g.setStroke(new BasicStroke(2));
                g.drawRoundRect(x + 2, y + 2, 96, 116, 15, 15);
            } else {
                g.setColor(hover ? new Color(200,200,255,200) : new Color(100,100,100,100));
                g.setStroke(new BasicStroke(hover ? 2 : 1));
                g.drawRoundRect(x, y, 100, 120, 15, 15);
            }
            int charSize = CELL_SIZE * 2;
            int charX = x + (100 - charSize) / 2, charY = y + 15;
            g.drawImage(characterImages[i], charX, charY, charSize, charSize, this);
            g.setFont(new Font("Monospaced", Font.BOLD, selected ? 14 : 12));
            g.setColor(selected ? Color.WHITE : new Color(200,200,200));
            fm = g.getFontMetrics();
            int nameX = x + (100 - fm.stringWidth(characterNames[i])) / 2;
            g.drawString(characterNames[i], nameX, y + 105);
            if (selected) {
                g.setColor(new Color(255,255,100));
                g.fillOval(x + 85, y + 5, 15, 15);
                g.setFont(new Font("Arial", Font.BOLD,12));
                g.setColor(Color.BLACK);
                g.drawString("✓", x + 88, y + 16);
            }
            g.setFont(new Font("Monospaced", Font.BOLD,10));
            g.setColor(new Color(200,200,200,150));
            g.drawString("[" + (i+1) + "]", x + 5, y + 15);
        }
        
        // Selected character display
        int centerX = getWidth() / 2;
        int selectedY = startY + 300;
        g.setFont(new Font("Monospaced", Font.BOLD,22));
        g.setColor(characterColors[selectedCharacter]);
        String selectedText = "SELECTED: " + characterNames[selectedCharacter];
        fm = g.getFontMetrics();
        g.drawString(selectedText, centerX - fm.stringWidth(selectedText) / 2, selectedY);
        
        // Tombol PLAY & BACK
int playY = getHeight() - 150;
int backY = getHeight() - 90;

// ============== TOMBOL PLAY ==============
// Hitung ukuran button PLAY berdasarkan teks
g.setFont(new Font("Monospaced", Font.BOLD, playButtonHovered ? 22 : 18));
String playText = "▶ PLAY AS " + characterNames[selectedCharacter];
FontMetrics playFm = g.getFontMetrics();
int playTextWidth = playFm.stringWidth(playText);
int playButtonWidth = Math.max(200, playTextWidth + 60); // Minimal 200px
int playButtonHeight = 45;
int playButtonX = centerX - playButtonWidth / 2;
int playButtonY = playY - playButtonHeight / 2;

// Background glow saat hover
if (playButtonHovered) {
    g.setColor(new Color(100, 255, 100, 60));
    g.fillRoundRect(playButtonX - 5, playButtonY - 5, 
                   playButtonWidth + 10, playButtonHeight + 10, 25, 25);
}

// Gradient button
GradientPaint playGrad = playButtonHovered ?
    new GradientPaint(playButtonX, playButtonY, 
                     new Color(100, 255, 150),
                     playButtonX, playButtonY + playButtonHeight, 
                     new Color(0, 200, 100)) :
    new GradientPaint(playButtonX, playButtonY, 
                     new Color(80, 220, 120),
                     playButtonX, playButtonY + playButtonHeight, 
                     new Color(0, 150, 80));
g.setPaint(playGrad);
g.fillRoundRect(playButtonX, playButtonY, 
               playButtonWidth, playButtonHeight, 22, 22);

// Border button
g.setColor(playButtonHovered ? Color.WHITE : new Color(200, 255, 200));
g.setStroke(new BasicStroke(playButtonHovered ? 3 : 2));
g.drawRoundRect(playButtonX, playButtonY, 
               playButtonWidth, playButtonHeight, 22, 22);

// Teks button PLAY
    g.setColor(Color.WHITE);
    int playTextX = centerX - playTextWidth / 2;
    int playTextY = playY + playFm.getHeight() / 4;
    g.drawString(playText, playTextX, playTextY);

// ============== TOMBOL BACK ==============
// Hitung ukuran button BACK berdasarkan teks
    g.setFont(new Font("Monospaced", Font.BOLD, backButtonHovered ? 20 : 18));
    String backText = "◀ BACK TO MENU";
    FontMetrics backFm = g.getFontMetrics();
    int backTextWidth = backFm.stringWidth(backText);
    int backButtonWidth = Math.max(200, backTextWidth + 60); // Minimal 200px
    int backButtonHeight = 45;
    int backButtonX = centerX - backButtonWidth / 2;
    int backButtonY = backY - backButtonHeight / 2;

// Background glow saat hover
if (backButtonHovered) {
    g.setColor(new Color(255, 100, 100, 50));
    g.fillRoundRect(backButtonX - 5, backButtonY - 5, 
                   backButtonWidth + 10, backButtonHeight + 10, 25, 25);
}

// Gradient button
GradientPaint backGrad = backButtonHovered ?
    new GradientPaint(backButtonX, backButtonY, 
                     new Color(255, 150, 150),
                     backButtonX, backButtonY + backButtonHeight, 
                     new Color(200, 50, 50)) :
    new GradientPaint(backButtonX, backButtonY, 
                     new Color(200, 100, 100),
                     backButtonX, backButtonY + backButtonHeight, 
                     new Color(150, 50, 50));
    g.setPaint(backGrad);
    g.fillRoundRect(backButtonX, backButtonY, 
                backButtonWidth, backButtonHeight, 22, 22);

    // Border button
    g.setColor(backButtonHovered ? Color.WHITE : new Color(255, 200, 200));
    g.setStroke(new BasicStroke(backButtonHovered ? 3 : 2));
    g.drawRoundRect(backButtonX, backButtonY, 
                backButtonWidth, backButtonHeight, 22, 22);

    // Teks button BACK
    g.setColor(Color.WHITE);
    int backTextX = centerX - backTextWidth / 2;
    int backTextY = backY + backFm.getHeight() / 4;
    g.drawString(backText, backTextX, backTextY);

    // ============== INSTRUCTION ==============
    g.setFont(new Font("Monospaced", Font.PLAIN, 14));
    g.setColor(new Color(200, 200, 255, 200));
    String inst = "Press 1-6 to select quickly | ENTER to play | ESC to go back";
    FontMetrics instFm = g.getFontMetrics();
    g.drawString(inst, (getWidth() - instFm.stringWidth(inst)) / 2, getHeight() - 40);
}
    
    // GAME (dari kode kedua)
    private void drawGame(Graphics2D g) {
        g.setColor(new Color(30,30,60));
        g.fillRect(0,0,getWidth(),getHeight());
        
        // Draw floor
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (floorImage != null) {
                    g.drawImage(floorImage, x*CELL_SIZE, y*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
                } else {
                    g.setColor(new Color(60,60,100));
                    g.fillRect(x*CELL_SIZE, y*CELL_SIZE, CELL_SIZE, CELL_SIZE);
                }
            }
        }
        
        // Draw coins dengan animasi
        long currentTime = System.currentTimeMillis();
        for (Point coin : coins) {
            float pulse = (float)(0.8 + 0.2 * Math.sin(currentTime / 200.0 + coin.x + coin.y));
            int offset = (int)(Math.sin(currentTime / 150.0 + coin.x * 0.7 + coin.y * 0.3) * 4);
            int drawSize = (int)(CELL_SIZE * pulse);
            int drawX = coin.x*CELL_SIZE + (CELL_SIZE - drawSize)/2;
            int drawY = coin.y*CELL_SIZE + (CELL_SIZE - drawSize)/2 - offset;
            if (coinImage != null) {
                g.drawImage(coinImage, drawX, drawY, drawSize, drawSize, null);
            } else {
                g.setColor(Color.YELLOW);
                g.fillOval(drawX, drawY, drawSize, drawSize);
            }
        }
        
        // Draw finish atau coin gate
        if (!isFinishOpen()) {
            if (coinGateImage != null) {
                g.drawImage(coinGateImage, finishX*CELL_SIZE, finishY*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
            } else {
                g.setColor(new Color(150,150,150,200));
                g.fillRect(finishX*CELL_SIZE, finishY*CELL_SIZE, CELL_SIZE, CELL_SIZE);
                g.setColor(Color.ORANGE);
                g.setFont(new Font("Arial", Font.BOLD,20));
                g.drawString("GATE", finishX*CELL_SIZE+5, finishY*CELL_SIZE+20);
            }
        } else {
            if (finishImage != null) {
                g.drawImage(finishImage, finishX*CELL_SIZE, finishY*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
            } else {
                g.setColor(Color.GREEN);
                g.fillRect(finishX*CELL_SIZE+4, finishY*CELL_SIZE+4, CELL_SIZE-8, CELL_SIZE-8);
            }
        }
        
        // Draw start
        if (startImage != null) {
            g.drawImage(startImage, startX*CELL_SIZE, startY*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
        } else {
            g.setColor(Color.CYAN);
            g.fillRect(startX*CELL_SIZE+4, startY*CELL_SIZE+4, CELL_SIZE-8, CELL_SIZE-8);
        }
        
        // Draw walls
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (maze[y][x] == 1) {
                    if (wallImage != null) {
                        g.drawImage(wallImage, x*CELL_SIZE, y*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
                    } else {
                        g.setColor(new Color(80,80,100));
                        g.fillRect(x*CELL_SIZE, y*CELL_SIZE, CELL_SIZE, CELL_SIZE);
                    }
                }
            }
        }
        
        // Draw monsters
        if (monster1Active && monsterImage1 != null) {
            g.drawImage(monsterImage1, monster1X*CELL_SIZE, monster1Y*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
        }
        if (monster2Active && monsterImage2 != null) {
            g.drawImage(monsterImage2, monster2X*CELL_SIZE, monster2Y*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
        }
        
        // Draw player
        if (playerImage != null) {
            g.drawImage(playerImage, playerX*CELL_SIZE, playerY*CELL_SIZE, CELL_SIZE, CELL_SIZE, null);
        } else {
            g.setColor(Color.BLUE);
            g.fillOval(playerX*CELL_SIZE+4, playerY*CELL_SIZE+4, CELL_SIZE-8, CELL_SIZE-8);
        }
        
        // Draw HUD 
        drawHUD(g);
        
        // Draw alert jika ada
        if (!alertText.isEmpty() && System.currentTimeMillis() - alertTime < 3000) {
            drawAlert(g);
        }
    }
    
    private void drawHUD(Graphics2D g) {
        long elapsed;
        if (state == GameState.PLAYING) {
            elapsed = (System.currentTimeMillis() - startTime) / 1000;
        } else if (state == GameState.WIN) {
            elapsed = finalTime; // GUNAKAN finalTime YANG SUDAH DISIMPAN
        } else {
            elapsed = 0;
        }
        
        // HUD di sudut kanan atas
        int hudWidth = 180, hudHeight = 90;
        int hudX = getWidth() - hudWidth - 10, hudY = 10;
        g.setColor(new Color(0,0,0,100));
        g.fillRoundRect(hudX, hudY, hudWidth, hudHeight, 10, 10);
        g.setColor(new Color(255,255,255,100));
        g.setStroke(new BasicStroke(2));
        g.drawRoundRect(hudX, hudY, hudWidth, hudHeight, 10, 10);
        g.setFont(new Font("Monospaced", Font.BOLD,14));
        g.setColor(Color.WHITE);
        int textX = hudX + 15;
        g.drawString("⏱️ Time: " + elapsed + "s", textX, hudY + 25);
        g.drawString("👣 Steps: " + stepsSinceStart, textX, hudY + 45);
        if (collectedCoins == TOTAL_COINS) {
            g.setColor(new Color(255,215,0));
        } else {
            g.setColor(new Color(255,255,150));
        }
        g.drawString("💰 Coins: " + collectedCoins + "/" + TOTAL_COINS, textX, hudY + 65);
        g.setFont(new Font("Monospaced", Font.PLAIN,10));
        g.setColor(new Color(200,200,200,150));
        g.drawString("ESC:Menu  R:Restart", hudX + 25, hudY + hudHeight + 15);
    }
    
    private void drawAlert(Graphics2D g) {
        g.setColor(new Color(0,0,0,180));
        g.fillRect(0,0,getWidth(),getHeight());
        Color textColor = alertText.contains("DEPAN") ? new Color(200,0,255) : Color.RED;
        g.setColor(textColor);
        g.setFont(new Font("Monospaced", Font.BOLD,32));
        FontMetrics fm = g.getFontMetrics();
        String[] lines = alertText.split(" ");
        int lineHeight = fm.getHeight();
        int totalHeight = lineHeight * lines.length;
        int startY = (getHeight() - totalHeight) / 2 + fm.getAscent();
        for (int i = 0; i < lines.length; i++) {
            int x = (getWidth() - fm.stringWidth(lines[i])) / 2;
            int y = startY + i * lineHeight;
            g.setColor(Color.BLACK);
            g.drawString(lines[i], x + 2, y + 2);
            g.setColor(textColor);
            g.drawString(lines[i], x, y);
        }
    }
    
    // WIN SCREEN 
    private void drawWinScreen(Graphics2D g) {
    // Draw confetti
    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, confettiAlpha));
    for (Confetti confetti : confettiList) confetti.draw(g);
    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
    
    // Dark overlay
    g.setColor(new Color(0,0,0,120));
    g.fillRect(0,0,getWidth(),getHeight());
    
    // Animation values
    float scale = winScreenScale, alpha = winScreenAlpha;
    int centerX = getWidth() / 2, centerY = getHeight() / 2;
    AffineTransform original = g.getTransform();
    g.translate(centerX, centerY);
    g.scale(scale, scale);
    g.translate(-centerX, -centerY);
    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
    
    // Win panel
    int panelWidth = 600, panelHeight = 450;
    int panelX = centerX - panelWidth / 2, panelY = centerY - panelHeight / 2 ;
    GradientPaint panelGradient = new GradientPaint(panelX,panelY,new Color(30,0,60,180),panelX+panelWidth,panelY+panelHeight,new Color(60,0,120,180));
    g.setPaint(panelGradient);
    g.fillRoundRect(panelX, panelY, panelWidth, panelHeight, 40, 40);
    g.setStroke(new BasicStroke(4));
    for (int i = 0; i < 3; i++) {
        g.setColor(new Color(100,100,255,80 - i*20));
        g.drawRoundRect(panelX - i, panelY - i, panelWidth + i*2, panelHeight + i*2, 40, 40);
    }
    
    // Congratulations text
    g.setFont(new Font("Monospaced", Font.BOLD,60));
    String[] congratsLines = {"🎉 VICTORY! 🎉"};
    int congratsY = panelY + 70;
    for (int i = 0; i < congratsLines.length; i++) {
        FontMetrics congratsFm = g.getFontMetrics(); // Variabel lokal
        int textX = centerX - congratsFm.stringWidth(congratsLines[i]) / 2;
        for (int j = 3; j > 0; j--) {
            g.setColor(new Color(255,215,0,60 - j*15));
            g.drawString(congratsLines[i], textX, congratsY + i*60 + j);
        }
        g.setColor(new Color(255,215,0));
        g.drawString(congratsLines[i], textX, congratsY + i*60);
    }
    
    // TAMBAHAN: Gambar karakter besar yang menang 
    int charSize = CELL_SIZE * 3;
    int charX = centerX - charSize / 2;
    int charY = congratsY + 30;
    g.drawImage(playerImage, charX, charY, charSize, charSize, this);
    
    // Nama karakter di bawah gambar
    g.setFont(new Font("Monospaced", Font.BOLD, 24));
    g.setColor(characterColors[selectedCharacter]);
    String heroText = "Hero: " + characterNames[selectedCharacter];
    FontMetrics heroFm = g.getFontMetrics(); // Variabel lokal
    g.drawString(heroText, centerX - heroFm.stringWidth(heroText) / 2, charY + charSize + 20);
    
    // Stats (GUNAKAN finalTime YANG SUDAH DISIMPAN)
    int statsY = charY + charSize + 60;
    g.setFont(new Font("Monospaced", Font.BOLD, 24));
    g.setColor(new Color(255,255,255,220));
    String[] stats = {
        "⏱️  Waktu: " + finalTime + " detik",
        "👣  Langkah: " + stepsSinceStart,
        "💰  Koin: " + collectedCoins + "/" + TOTAL_COINS + " ✅"
    };
    for (int i = 0; i < stats.length; i++) {
        FontMetrics statsFm = g.getFontMetrics(); // Variabel lokal
        int textX = centerX - statsFm.stringWidth(stats[i]) / 2 - 10;
        g.setColor(new Color(0,0,0,100));
        g.drawString(stats[i], textX + 1, statsY + i*40 + 1);
        g.setColor(new Color(255,255,255,220));
        g.drawString(stats[i], textX, statsY + i*40);
    }
    
    // Draw buttons
        drawWinScreenButtons(g, panelX, panelY, panelWidth, panelHeight);
        g.setTransform(original);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
    
    // Instruction
        g.setFont(new Font("Monospaced", Font.PLAIN,16));
        g.setColor(new Color(255,255,255,180));
        String instruction = "Tekan R untuk main lagi atau H untuk kembali ke menu";
        FontMetrics instFm = g.getFontMetrics(); // Variabel lokal
        g.drawString(instruction, (getWidth() - instFm.stringWidth(instruction)) / 2, getHeight() - 50);
    }
    
    private void drawWinScreenButtons(Graphics2D g, int panelX, int panelY, int panelWidth, int panelHeight) {
        int buttonY = panelY + panelHeight - 80;
        int buttonWidth = 50, buttonHeight = 45, buttonSpacing = 20;
        String[] buttonTexts = {"🏠", "🔄", "❌"};
        Color[] buttonColors = {
            new Color(100,100,255,200),
            new Color(100,200,100,200),
            new Color(255,100,100,200)
        };
        int totalButtonsWidth = (buttonWidth * 3) + (buttonSpacing * 2);
        int startX = panelX + (panelWidth - totalButtonsWidth) / 2;
        
        for (int i = 0; i < 3; i++) {
            int buttonX = startX + i * (buttonWidth + buttonSpacing);
            boolean hover = winButtonHovered[i];
            
            // Button gradient dengan transparansi
            GradientPaint btnGradient = new GradientPaint(
                buttonX, buttonY, 
                hover ? new Color(buttonColors[i].getRed(), buttonColors[i].getGreen(), buttonColors[i].getBlue(), 220) : buttonColors[i],
                buttonX, buttonY + buttonHeight,
                hover ? new Color(buttonColors[i].getRed() - 30, buttonColors[i].getGreen() - 30, buttonColors[i].getBlue() - 30, 200) : 
                       new Color(buttonColors[i].getRed() - 30, buttonColors[i].getGreen() - 30, buttonColors[i].getBlue() - 30, 180)
            );
            
            g.setPaint(btnGradient);
            g.fillRoundRect(buttonX, buttonY, buttonWidth, buttonHeight, 20, 20);
            
            // Button border transparan
            g.setColor(hover ? new Color(255,255,255,180) : new Color(255,255,255,100));
            g.setStroke(new BasicStroke(2));
            g.drawRoundRect(buttonX, buttonY, buttonWidth, buttonHeight, 20, 20);
            
            // Button text
            g.setFont(new Font("Monospaced", Font.BOLD, hover ? 16 : 15));
            g.setColor(Color.WHITE);
            
            FontMetrics fm = g.getFontMetrics();
            int textX = buttonX + (buttonWidth - fm.stringWidth(buttonTexts[i])) / 2;
            int textY = buttonY + buttonHeight / 2 + fm.getHeight() / 4;
            
            // Text shadow
            g.setColor(new Color(0,0,0,100));
            g.drawString(buttonTexts[i], textX + 1, textY + 1);
            
            // Main text
            g.setColor(Color.WHITE);
            g.drawString(buttonTexts[i], textX, textY);
            
            // Hover effect dengan transparansi
            if (hover) {
                g.setColor(new Color(255,255,255,40));
                g.fillRoundRect(buttonX + 5, buttonY + 5, buttonWidth - 10, buttonHeight - 10, 15, 15);
            }
        }
    }
    
    // MAIN METHOD
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            MazeRunner2D game = new MazeRunner2D();
            JFrame frame = new JFrame("🎮 Maze Runner 2D – Character Select Edition");
            frame.add(game);
            frame.pack();
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);
            frame.setResizable(false);
            frame.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}