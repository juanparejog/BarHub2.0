import { partesIguales } from './cuenta';

describe('partesIguales', () => {
  it('reparte los céntimos sin perder ninguno', () => {
    expect(partesIguales(10, 3)).toEqual([3.34, 3.33, 3.33]);
    expect(partesIguales(11.5, 2)).toEqual([5.75, 5.75]);
    expect(partesIguales(0.05, 2)).toEqual([0.03, 0.02]);
    expect(partesIguales(10, 3).reduce((a, b) => a + b, 0)).toBeCloseTo(10, 10);
  });

  it('con menos de una persona, una', () => {
    expect(partesIguales(8, 0)).toEqual([8]);
    expect(partesIguales(8, 2.7)).toEqual([4, 4]);
  });
});
