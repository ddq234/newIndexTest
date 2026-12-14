/**
 * 环境列表变更的发布订阅（跨页面共享）。
 * 环境配置抽屉可能有多个入口（页面内设置按钮、顶部导航栏的全局入口等），
 * 任一入口新建、复制、删除或修改环境后，通过这里通知所有正在展示环境下拉的页面刷新列表，
 * 避免只在页面自己的抽屉关闭时才刷新、从顶部导航栏改环境后下拉仍是旧数据。
 */
import mitt, { Handler } from 'mitt';

type EnvListChangeHandler = () => void;

const emitter = mitt();

const key = Symbol('ENV_LIST_CHANGE');

export function emitEnvListChanged() {
  emitter.emit(key);
}

export function listenerEnvListChange(handler: EnvListChangeHandler) {
  emitter.on(key, handler as Handler);
}

export function removeEnvListListener(handler: EnvListChangeHandler) {
  emitter.off(key, handler as Handler);
}
