import { jsx as _jsx, jsxs as _jsxs } from "react/jsx-runtime";
import React from 'react';
import { Canvas } from '@react-three/fiber';
import { OrbitControls, Stars, Environment, PerspectiveCamera } from '@react-three/drei';
import { useSystemStore } from '../store';
import { HexNode } from './ServiceNode';
import { EffectComposer, Bloom, Glitch } from '@react-three/postprocessing';
export const Scene = () => {
    const nodes = useSystemStore(state => state.nodes);
    const isAttackMode = useSystemStore(state => state.isAttackMode);
    return (_jsx("div", { className: "w-full h-screen bg-cyber-dark", children: _jsxs(Canvas, { children: [_jsx(PerspectiveCamera, { makeDefault: true, position: [0, 8, 10], fov: 50 }), _jsx(OrbitControls, { enablePan: true, enableZoom: true, enableRotate: true }), _jsx("ambientLight", { intensity: 0.5 }), _jsx("pointLight", { position: [10, 10, 10], intensity: 1, color: "#00f3ff" }), _jsx("pointLight", { position: [-10, -10, -10], intensity: 0.5, color: "#7000ff" }), _jsx(Stars, { radius: 100, depth: 50, count: 5000, factor: 4, saturation: 0, fade: true, speed: 1 }), _jsx("gridHelper", { args: [50, 50, 0x1a1a3a, 0x0a0a20], position: [0, -2, 0] }), nodes.map(node => (_jsx(HexNode, { node: node }, node.id))), _jsxs(EffectComposer, { children: [_jsx(Bloom, { luminanceThreshold: 0.2, luminanceSmoothing: 0.9, height: 300, intensity: 1.5 }), isAttackMode && (_jsx(Glitch, { delay: [1.5, 3.5], duration: [0.6, 1.0], strength: [0.3, 1.0] }))] })] }) }));
};
//# sourceMappingURL=Scene.js.map