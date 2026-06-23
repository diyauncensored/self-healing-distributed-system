export interface ServiceNode {
    id: string;
    name: string;
    status: 'healthy' | 'warning' | 'critical' | 'healing';
    cpu: number;
    memory: number;
    position: [number, number, number];
}
interface SystemState {
    nodes: ServiceNode[];
    selectedNode: string | null;
    activeTool: string | null;
    systemHealth: number;
    isAttackMode: boolean;
    setNodes: (nodes: ServiceNode[]) => void;
    selectNode: (id: string | null) => void;
    setActiveTool: (tool: string | null) => void;
    toggleAttackMode: () => void;
    updateNodeStatus: (id: string, status: ServiceNode['status']) => void;
}
export declare const useSystemStore: import("zustand").UseBoundStore<import("zustand").StoreApi<SystemState>>;
export {};
//# sourceMappingURL=store.d.ts.map