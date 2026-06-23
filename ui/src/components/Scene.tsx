import React from 'react'
import { Canvas } from '@react-three/fiber'
import { OrbitControls, Stars, PerspectiveCamera } from '@react-three/drei'
import { useSystemStore } from '../store'
import { HexNode } from './ServiceNode'

export const Scene = () => {
    const nodes = useSystemStore(state => state.nodes)
    const isAttackMode = useSystemStore(state => state.isAttackMode)

    return (
        <div className="relative w-full h-full min-h-[640px] bg-[#050510] overflow-hidden">
            <div className="absolute inset-0 bg-[radial-gradient(circle_at_top,_rgba(0,243,255,0.12),_transparent_40%),radial-gradient(circle_at_bottom_right,_rgba(112,0,255,0.14),_transparent_35%)]" />
            <Canvas camera={{ position: [0, 8, 10], fov: 50 }}>
                <PerspectiveCamera makeDefault position={[0, 8, 10]} fov={50} />
                <OrbitControls makeDefault />

                {/* Lighting */}
                <ambientLight intensity={0.5} />
                <pointLight position={[10, 10, 10]} intensity={1} color="#00f3ff" />
                <pointLight position={[-10, -10, -10]} intensity={0.5} color="#7000ff" />

                {/* Environment */}
                <Stars radius={100} depth={50} count={5000} factor={4} saturation={0} fade speed={1} />
                <gridHelper args={[50, 50, 0x1a1a3a, 0x0a0a20]} position={[0, -2, 0]} />

                {/* Service Nodes */}
                {nodes.map(node => (
                    <HexNode key={node.id} node={node} />
                ))}

                {isAttackMode && (
                    <mesh position={[0, 0, 0]}>
                        <sphereGeometry args={[0.2, 16, 16]} />
                        <meshBasicMaterial color="#ff003c" />
                    </mesh>
                )}
            </Canvas>
        </div>
    )
}
