package com.pool8.core;

import com.jme3.app.SimpleApplication;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.collision.PhysicsCollisionObject;
import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.collision.shapes.SphereCollisionShape;
import com.jme3.bullet.control.GhostControl;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Sphere;
import com.jme3.system.AppSettings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main entry point for the 3D 8-Ball Pool Game.
 * Sets up jMonkeyEngine 3, Minie Bullet Physics, the 3D pool table,
 * 16 racked spheres, pocket triggers, and cue aiming/shooting controls.
 */
public class Main extends SimpleApplication implements ActionListener, AnalogListener {

    // Standard pool table proportions (scaled to jME units: 1 unit = 1 meter)
    private static final float TABLE_WIDTH = 1.42f;
    private static final float TABLE_LENGTH = 2.84f;
    private static final float BALL_RADIUS = 0.0285f;
    private static final float BALL_MASS = 0.17f;

    private BulletAppState bulletAppState;
    private final PoolRulesEngine rulesEngine = new PoolRulesEngine();

    private final Map<Integer, Geometry> ballGeometries = new HashMap<>();
    private final Map<Integer, RigidBodyControl> ballControls = new HashMap<>();
    private final List<GhostControl> pocketTriggers = new ArrayList<>();

    private Geometry cueBallGeo;
    private RigidBodyControl cueBallControl;

    // Aiming & Camera state
    private float aimAngle = 0f;
    private float shotPower = 1.2f;
    private BitmapText hudText;

    public static void main(String[] args) {
        Main app = new Main();
        AppSettings settings = new AppSettings(true);
        settings.setTitle("3D Online 8-Ball Pool");
        settings.setResolution(1280, 720);
        settings.setSamples(4);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        // 1. Initialize Minie Physics
        bulletAppState = new BulletAppState();
        stateManager.attach(bulletAppState);
        bulletAppState.getPhysicsSpace().setGravity(new Vector3f(0, -9.81f, 0));

        // 2. Setup Camera & Lighting
        flyCam.setEnabled(false); // Custom orbit/aim camera
        setupLighting();
        setupHUD();

        // 3. Build 3D Table, Cushions, and 6 Pocket Triggers
        buildPoolTable();
        buildPocketTriggers();

        // 4. Spawn Cue Ball & 15 Object Balls in Triangle Rack
        spawnBalls();

        // 5. Register Input Controls
        setupInputs();
        updateCameraPosition();
    }

    private void setupLighting() {
        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-0.3f, -1.0f, -0.3f).normalizeLocal());
        sun.setColor(ColorRGBA.White);
        rootNode.addLight(sun);
        viewPort.setBackgroundColor(new ColorRGBA(0.08f, 0.1f, 0.14f, 1f));
    }

    private void setupHUD() {
        hudText = new BitmapText(guiFont);
        hudText.setSize(guiFont.getCharSet().getRenderedSize() * 1.2f);
        hudText.setColor(ColorRGBA.White);
        hudText.setLocalTranslation(20, settings.getHeight() - 20, 0);
        guiNode.attachChild(hudText);
    }

    private void buildPoolTable() {
        // Table Bed
        Box bedMesh = new Box(TABLE_WIDTH / 2f, 0.05f, TABLE_LENGTH / 2f);
        Geometry bedGeo = new Geometry("TableBed", bedMesh);
        Material feltMat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        feltMat.setBoolean("UseMaterialColors", true);
        feltMat.setColor("Diffuse", new ColorRGBA(0.05f, 0.42f, 0.18f, 1f));
        feltMat.setColor("Ambient", new ColorRGBA(0.02f, 0.2f, 0.08f, 1f));
        bedGeo.setMaterial(feltMat);
        bedGeo.setLocalTranslation(0, -0.05f, 0);

        RigidBodyControl bedPhysics = new RigidBodyControl(
                new BoxCollisionShape(new Vector3f(TABLE_WIDTH / 2f, 0.05f, TABLE_LENGTH / 2f)), 0f);
        bedPhysics.setFriction(0.25f);
        bedPhysics.setRestitution(0.5f);
        bedGeo.addControl(bedPhysics);
        rootNode.attachChild(bedGeo);
        bulletAppState.getPhysicsSpace().add(bedPhysics);

        // Cushions (4 rails)
        float railHeight = 0.04f;
        float railThickness = 0.05f;
        createCushion("TopRail", 0, railHeight / 2f, -TABLE_LENGTH / 2f - railThickness / 2f,
                TABLE_WIDTH / 2f, railHeight / 2f, railThickness / 2f);
        createCushion("BottomRail", 0, railHeight / 2f, TABLE_LENGTH / 2f + railThickness / 2f,
                TABLE_WIDTH / 2f, railHeight / 2f, railThickness / 2f);
        createCushion("LeftRail", -TABLE_WIDTH / 2f - railThickness / 2f, railHeight / 2f, 0,
                railThickness / 2f, railHeight / 2f, TABLE_LENGTH / 2f);
        createCushion("RightRail", TABLE_WIDTH / 2f + railThickness / 2f, railHeight / 2f, 0,
                railThickness / 2f, railHeight / 2f, TABLE_LENGTH / 2f);
    }

    private void createCushion(String name, float x, float y, float z, float hx, float hy, float hz) {
        Box box = new Box(hx, hy, hz);
        Geometry geo = new Geometry(name, box);
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", new ColorRGBA(0.35f, 0.18f, 0.08f, 1f));
        geo.setMaterial(mat);
        geo.setLocalTranslation(x, y, z);

        RigidBodyControl rbc = new RigidBodyControl(new BoxCollisionShape(new Vector3f(hx, hy, hz)), 0f);
        rbc.setRestitution(0.85f); // Bouncy cushions
        geo.addControl(rbc);
        rootNode.attachChild(geo);
        bulletAppState.getPhysicsSpace().add(rbc);
    }

    private void buildPocketTriggers() {
        float px = TABLE_WIDTH / 2f;
        float pz = TABLE_LENGTH / 2f;
        Vector3f[] pocketPositions = {
                new Vector3f(-px, 0, -pz), new Vector3f(px, 0, -pz),
                new Vector3f(-px, 0, 0),   new Vector3f(px, 0, 0),
                new Vector3f(-px, 0, pz),  new Vector3f(px, 0, pz)
        };

        for (int i = 0; i < pocketPositions.length; i++) {
            Node pocketNode = new Node("Pocket_" + i);
            pocketNode.setLocalTranslation(pocketPositions[i]);
            GhostControl ghost = new GhostControl(new SphereCollisionShape(BALL_RADIUS * 2.1f));
            pocketNode.addControl(ghost);
            rootNode.attachChild(pocketNode);
            bulletAppState.getPhysicsSpace().add(ghost);
            pocketTriggers.add(ghost);
        }
    }

    private void spawnBalls() {
        // Cue Ball (0)
        cueBallGeo = createBall(0, new Vector3f(0, BALL_RADIUS, TABLE_LENGTH * 0.25f), ColorRGBA.White);
        cueBallControl = cueBallGeo.getControl(RigidBodyControl.class);

        // 15 Object Balls in Standard Triangle Rack
        float startZ = -TABLE_LENGTH * 0.25f;
        float rowSpacing = BALL_RADIUS * 1.75f;
        int ballNumber = 1;

        for (int row = 0; row < 5; row++) {
            for (int col = 0; col <= row; col++) {
                float x = (col - row / 2f) * (BALL_RADIUS * 2.02f);
                float z = startZ - row * rowSpacing;
                ColorRGBA color = (ballNumber == 8) ? ColorRGBA.Black
                        : (ballNumber <= 7 ? ColorRGBA.Red : ColorRGBA.Yellow);
                createBall(ballNumber, new Vector3f(x, BALL_RADIUS, z), color);
                ballNumber++;
            }
        }
    }

    private Geometry createBall(int number, Vector3f position, ColorRGBA color) {
        Sphere sphere = new Sphere(24, 24, BALL_RADIUS);
        Geometry geo = new Geometry("Ball_" + number, sphere);
        geo.setUserData("ballNumber", number);

        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", color);
        mat.setColor("Specular", ColorRGBA.White);
        mat.setFloat("Shininess", 64f);
        geo.setMaterial(mat);
        geo.setLocalTranslation(position);

        RigidBodyControl rbc = new RigidBodyControl(new SphereCollisionShape(BALL_RADIUS), BALL_MASS);
        rbc.setRestitution(0.92f);
        rbc.setFriction(0.2f);
        rbc.setDamping(0.15f, 0.25f); // Rolling resistance
        geo.addControl(rbc);

        rootNode.attachChild(geo);
        bulletAppState.getPhysicsSpace().add(rbc);

        ballGeometries.put(number, geo);
        ballControls.put(number, rbc);
        return geo;
    }

    private void setupInputs() {
        inputManager.addMapping("AimLeft", new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("AimRight", new KeyTrigger(KeyInput.KEY_D), new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("PowerUp", new KeyTrigger(KeyInput.KEY_W), new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        inputManager.addMapping("PowerDown", new KeyTrigger(KeyInput.KEY_S), new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        inputManager.addMapping("Shoot", new KeyTrigger(KeyInput.KEY_SPACE), new MouseButtonTrigger(MouseInput.BUTTON_LEFT));

        inputManager.addListener(this, "AimLeft", "AimRight", "PowerUp", "PowerDown", "Shoot");
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (rulesEngine.getCurrentState() != PoolRulesEngine.GameState.AIMING) return;

        switch (name) {
            case "AimLeft" -> aimAngle += 1.5f * tpf;
            case "AimRight" -> aimAngle -= 1.5f * tpf;
            case "PowerUp" -> shotPower = FastMath.clamp(shotPower + 0.8f * tpf, 0.2f, 3.0f);
            case "PowerDown" -> shotPower = FastMath.clamp(shotPower - 0.8f * tpf, 0.2f, 3.0f);
        }
        updateCameraPosition();
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (name.equals("Shoot") && isPressed && rulesEngine.getCurrentState() == PoolRulesEngine.GameState.AIMING) {
            Vector3f dir = new Vector3f(FastMath.sin(aimAngle), 0, FastMath.cos(aimAngle)).normalizeLocal();
            Vector3f impulse = dir.mult(shotPower);
            cueBallControl.applyImpulse(impulse, Vector3f.ZERO);
            rulesEngine.onShotStarted();
        }
    }

    @Override
    public void simpleUpdate(float tpf) {
        checkPocketedBalls();

        if (rulesEngine.getCurrentState() == PoolRulesEngine.GameState.BALLS_MOVING && areAllBallsStopped()) {
            rulesEngine.evaluateTurn();
            if (rulesEngine.getCurrentState() == PoolRulesEngine.GameState.BALL_IN_HAND) {
                resetCueBall();
            }
            updateCameraPosition();
        }

        hudText.setText(String.format("Player %d | State: %s | Power: %.2f | Aim: %.0f deg",
                rulesEngine.getCurrentPlayer(),
                rulesEngine.getCurrentState(),
                shotPower,
                aimAngle * FastMath.RAD_TO_DEG));
    }

    private void checkPocketedBalls() {
        for (GhostControl pocket : pocketTriggers) {
            for (PhysicsCollisionObject obj : pocket.getOverlappingObjects()) {
                if (obj.getUserObject() instanceof Geometry geo) {
                    Integer ballNum = geo.getUserData("ballNumber");
                    if (ballNum != null) {
                        rulesEngine.onBallPocketed(ballNum);
                        if (ballNum == 0) {
                            cueBallControl.setLinearVelocity(Vector3f.ZERO);
                            cueBallControl.setAngularVelocity(Vector3f.ZERO);
                            cueBallControl.setPhysicsLocation(new Vector3f(0, -5f, 0)); // Hide until turn ends
                        } else {
                            bulletAppState.getPhysicsSpace().remove(obj);
                            geo.removeFromParent();
                            ballControls.remove(ballNum);
                        }
                    }
                }
            }
        }
    }

    private boolean areAllBallsStopped() {
        for (RigidBodyControl rbc : ballControls.values()) {
            if (rbc.getLinearVelocity().lengthSquared() > 0.0004f) {
                return false;
            }
        }
        return true;
    }

    private void resetCueBall() {
        cueBallControl.setLinearVelocity(Vector3f.ZERO);
        cueBallControl.setAngularVelocity(Vector3f.ZERO);
        cueBallControl.setPhysicsLocation(new Vector3f(0, BALL_RADIUS, TABLE_LENGTH * 0.25f));
    }

    private void updateCameraPosition() {
        Vector3f cuePos = cueBallControl.getPhysicsLocation();
        Vector3f offset = new Vector3f(-FastMath.sin(aimAngle) * 0.8f, 0.45f, -FastMath.cos(aimAngle) * 0.8f);
        cam.setLocation(cuePos.add(offset));
        cam.lookAt(cuePos, Vector3f.UNIT_Y);
    }
}
